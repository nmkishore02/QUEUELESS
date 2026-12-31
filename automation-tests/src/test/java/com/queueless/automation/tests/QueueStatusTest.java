package com.queueless.automation.tests;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.util.Map;

import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import com.queueless.automation.core.ApiClient;
import com.queueless.automation.core.BaseTest;
import com.queueless.automation.pages.CustomerDashboardPage;

/**
 * The customer's screen must follow the queue WITHOUT a page reload (it asks
 * the server every 5 seconds). Other people's actions are done through the
 * API while the browser stays on the customer's dashboard.
 */
public class QueueStatusTest extends BaseTest {

    private ApiClient.Customer ahead;
    private Map<String, Object> aheadToken;
    private CustomerDashboardPage dashboard;
    private String myToken;

    /** Start: one other customer is ahead in Cash Deposit; our customer is second. */
    @BeforeMethod(alwaysRun = true, dependsOnMethods = "startBrowser")
    public void joinQueueBehindAnotherCustomer() {
        api.clearActiveTokens();
        ahead = api.createCustomer("Customer Ahead");
        aheadToken = api.generateToken(ahead, "B");
        ApiClient.Customer me = api.createCustomer("Queue Watcher");
        dashboard = openLoginPage().loginAsCustomer(me.email(), me.password());
        myToken = dashboard.getToken("B");
        assertEquals(dashboard.ticketPosition(myToken), "2", "precondition: second in the queue");
    }

    @Test(groups = {"smoke", "regression"}, description = "Position moves from 2 to 1 when the customer ahead cancels")
    public void positionMovesUpWhenCustomerAheadCancels() {
        assertEquals(dashboard.ticketWait(myToken), "5 min");

        api.cancelToken(ahead, aheadToken.get("id"));

        dashboard.waitForPosition(myToken, "1");
        assertEquals(dashboard.ticketAhead(myToken), "0");
        assertEquals(dashboard.ticketWait(myToken), "No wait");
    }

    @Test(groups = "regression", description = "Position moves up when the admin calls the customer ahead")
    public void positionMovesUpWhenCustomerAheadIsCalled() {
        api.callNext("B");

        dashboard.waitForPosition(myToken, "1");
        assertEquals(dashboard.ticketStatus(myToken), "WAITING");
    }

    @Test(groups = "regression", description = "When called, the ticket says it is the customer's turn and cannot be cancelled")
    public void customerIsToldWhenCalled() {
        api.callNext("B");   // the customer ahead
        api.callNext("B");   // our customer

        dashboard.waitForStatus(myToken, "CALLED");
        assertTrue(dashboard.ticketTurnMessage(myToken).contains("It is your turn"));
        assertTrue(dashboard.waitForToast("it is your turn"));
        assertFalse(dashboard.hasCancelButton(myToken), "a called token has no Cancel button");
    }

    @Test(groups = "regression", description = "After the admin completes the token it moves to history as Completed")
    public void completedTokenMovesToHistory() {
        api.callNext("B");
        Map<String, Object> mine = api.callNext("B");
        dashboard.waitForStatus(myToken, "CALLED");

        api.setStatus(mine.get("id"), "COMPLETED");

        dashboard.waitForTicketGone(myToken);
        assertEquals(dashboard.historyStatus(myToken), "COMPLETED");
        dashboard.waitForGetTokenEnabled("B");
    }
}
