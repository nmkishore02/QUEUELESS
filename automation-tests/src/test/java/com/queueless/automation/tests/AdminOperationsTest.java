package com.queueless.automation.tests;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.util.List;
import java.util.Map;

import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import com.queueless.automation.core.BaseTest;
import com.queueless.automation.pages.AdminDashboardPage;

public class AdminOperationsTest extends BaseTest {

    private String firstToken;    // Cash Deposit, first in line
    private String secondToken;   // Cash Deposit, second in line
    private String otherToken;    // Loan Enquiry
    private AdminDashboardPage admin;

    /** Start: two customers waiting for Cash Deposit (B), one for Loan Enquiry (C); admin logged in. */
    @BeforeMethod(alwaysRun = true, dependsOnMethods = "startBrowser")
    public void fillQueuesAndLogIn() {
        api.clearActiveTokens();
        firstToken = number(api.generateToken(api.createCustomer("First Customer"), "B"));
        secondToken = number(api.generateToken(api.createCustomer("Second Customer"), "B"));
        otherToken = number(api.generateToken(api.createCustomer("Loan Customer"), "C"));
        admin = openLoginPage().loginAsAdmin();
        admin.waitForRow(firstToken);
    }

    private static String number(Map<String, Object> token) {
        return (String) token.get("tokenNumber");
    }

    @Test(groups = {"smoke", "regression"}, description = "The active list shows waiting customers with only the Cancel action")
    public void activeTokensAreListed() {
        assertEquals(admin.rowTokenNumbers().size(), 3);
        assertEquals(admin.rowCustomerName(firstToken), "First Customer");
        assertEquals(admin.rowStatus(firstToken), "WAITING");
        assertEquals(admin.rowActions(firstToken), List.of("Cancel"));
        assertEquals(admin.queueWaiting("B"), 2);
        assertEquals(admin.queueWaiting("C"), 1);
        assertEquals(admin.stat("waiting"), 3);
    }

    @Test(groups = {"smoke", "regression"}, description = "Call next calls the customer who has waited longest")
    public void callNextCallsTheFirstInLine() {
        admin.callNext("B");

        assertTrue(admin.waitForToast("Now calling " + firstToken));
        admin.waitForRowStatus(firstToken, "CALLED");
        assertEquals(admin.rowStatus(secondToken), "WAITING", "the second customer is still waiting");
        admin.waitForQueueWaiting("B", 1);
        assertEquals(admin.queueAtCounter("B"), 1);
        assertEquals(admin.rowActions(firstToken), List.of("Complete", "No show", "Cancel"));
    }

    @Test(groups = "regression", description = "Completing a called token removes it from the active list and counts it")
    public void completeCalledToken() {
        int completedBefore = admin.stat("completed");
        admin.callNext("B");
        admin.waitForRowStatus(firstToken, "CALLED");

        admin.complete(firstToken);

        assertTrue(admin.waitForToast("Token " + firstToken + " completed"));
        admin.waitForRowGone(firstToken);
        admin.waitForStat("completed", completedBefore + 1);
    }

    @Test(groups = "regression", description = "No-show asks for confirmation, then removes the token and counts it")
    public void markNoShow() {
        int noShowBefore = admin.stat("noshow");
        admin.callNext("B");
        admin.waitForRowStatus(firstToken, "CALLED");

        admin.clickNoShow(firstToken);
        assertTrue(admin.confirmDialogMessage().contains(firstToken));
        admin.acceptConfirmDialog();

        assertTrue(admin.waitForToast("marked as no-show"));
        admin.waitForRowGone(firstToken);
        admin.waitForStat("noshow", noShowBefore + 1);
    }

    @Test(groups = "regression", description = "Dismissing the no-show dialog changes nothing")
    public void dismissingNoShowKeepsTheToken() {
        admin.callNext("B");
        admin.waitForRowStatus(firstToken, "CALLED");

        admin.clickNoShow(firstToken);
        admin.dismissConfirmDialog();

        assertEquals(admin.rowStatus(firstToken), "CALLED");
    }

    @Test(groups = "regression", description = "The admin can cancel a waiting token after confirming")
    public void cancelWaitingToken() {
        int cancelledBefore = admin.stat("cancelled");

        admin.clickCancel(secondToken);
        admin.acceptConfirmDialog();

        assertTrue(admin.waitForToast("Token " + secondToken + " cancelled"));
        admin.waitForRowGone(secondToken);
        admin.waitForStat("cancelled", cancelledBefore + 1);
        admin.waitForQueueWaiting("B", 1);
    }

    @Test(groups = "regression", description = "Call next is disabled when nobody is waiting")
    public void callNextIsDisabledForAnEmptyQueue() {
        assertFalse(admin.isCallNextEnabled("A"), "Account Opening has nobody waiting");
        assertEquals(admin.callNextButtonText("A"), "No one waiting");

        admin.callNext("C");   // the only Loan Enquiry customer
        admin.waitForRowStatus(otherToken, "CALLED");

        admin.waitForQueueWaiting("C", 0);
        assertFalse(admin.isCallNextEnabled("C"));
    }

    @Test(groups = "regression", description = "The service and status filters narrow the list")
    public void filtersNarrowTheList() {
        admin.filterByServiceName("Loan Enquiry");
        admin.waitForRowGone(firstToken);
        assertEquals(admin.rowTokenNumbers(), List.of(otherToken));

        admin.filterByStatus("COMPLETED");
        assertEquals(admin.emptyTableMessage(), "No tokens match this view.");

        admin.filterByStatus("ALL");
        admin.waitForRow(otherToken);
        assertFalse(admin.hasRow(firstToken), "still filtered to Loan Enquiry");
    }
}
