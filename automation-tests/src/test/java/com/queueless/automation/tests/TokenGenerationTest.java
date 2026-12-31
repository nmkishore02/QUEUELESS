package com.queueless.automation.tests;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import com.queueless.automation.core.ApiClient;
import com.queueless.automation.core.BaseTest;
import com.queueless.automation.pages.CustomerDashboardPage;

/** Cash Deposit (code B) takes 5 minutes per customer; Account Opening (A) takes 15. */
public class TokenGenerationTest extends BaseTest {

    private ApiClient.Customer customer;
    private CustomerDashboardPage dashboard;

    /** Each test starts with empty queues, a new customer, and that customer logged in. */
    @BeforeMethod(alwaysRun = true, dependsOnMethods = "startBrowser")
    public void emptyQueuesAndLogIn() {
        api.clearActiveTokens();
        customer = api.createCustomer("Token Tester");
        dashboard = openLoginPage().loginAsCustomer(customer.email(), customer.password());
    }

    @Test(groups = {"smoke", "regression"}, description = "First customer in an empty queue gets position 1 and no wait")
    public void firstTokenIsPositionOne() {
        String token = dashboard.getToken("B");

        assertTrue(token.matches("B-\\d{3}"), "token number format, was " + token);
        assertTrue(dashboard.waitForToast("Your token for Cash Deposit is " + token));
        assertEquals(dashboard.ticketStatus(token), "WAITING");
        assertEquals(dashboard.ticketPosition(token), "1");
        assertEquals(dashboard.ticketAhead(token), "0");
        assertEquals(dashboard.ticketWait(token), "No wait");
    }

    @Test(groups = "regression", description = "With two customers ahead: position 3 and wait = 2 x 5 minutes")
    public void positionAndWaitCountCustomersAhead() {
        api.generateToken(api.createCustomer("Ahead One"), "B");
        api.generateToken(api.createCustomer("Ahead Two"), "B");
        dashboard.open().waitUntilLoaded();   // reload so the card shows the two waiting customers

        assertEquals(dashboard.serviceWaitingCount("B"), "2");
        String token = dashboard.getToken("B");

        assertEquals(dashboard.ticketPosition(token), "3");
        assertEquals(dashboard.ticketAhead(token), "2");
        assertEquals(dashboard.ticketWait(token), "10 min");
    }

    @Test(groups = "regression", description = "A customer cannot take a second token for the same service")
    public void duplicateTokenIsPrevented() {
        dashboard.getToken("B");

        assertFalse(dashboard.isGetTokenEnabled("B"), "Get token is disabled for the same service");
        assertEquals(dashboard.getTokenButtonText("B"), "You have a token");
        assertTrue(dashboard.isGetTokenEnabled("A"), "other services stay available");
        assertEquals(dashboard.activeTicketCount(), 1);
    }

    @Test(groups = "regression", description = "A customer can hold one token in each of two services")
    public void tokensForTwoServices() {
        String first = dashboard.getToken("B");
        String second = dashboard.getToken("A");

        assertEquals(dashboard.activeTicketCount(), 2);
        assertTrue(first.startsWith("B-") && second.startsWith("A-"));
    }

    @Test(groups = "regression", description = "Cancelling moves the token to history and allows a new one")
    public void cancelTokenMovesItToHistory() {
        String token = dashboard.getToken("B");

        dashboard.clickCancel(token);
        assertTrue(dashboard.confirmDialogMessage().contains(token), "the dialog names the token");
        dashboard.acceptConfirmDialog();

        dashboard.waitForTicketGone(token);
        assertEquals(dashboard.historyStatus(token), "CANCELLED");
        dashboard.waitForGetTokenEnabled("B");

        String next = dashboard.getToken("B");
        assertTrue(next.compareTo(token) > 0, "a new number is issued, not the old one: " + token + " then " + next);
    }

    @Test(groups = "regression", description = "Choosing 'Keep it' in the dialog leaves the token active")
    public void dismissingTheCancelDialogKeepsTheToken() {
        String token = dashboard.getToken("B");

        dashboard.clickCancel(token);
        dashboard.dismissConfirmDialog();

        assertTrue(dashboard.hasTicket(token));
        assertEquals(dashboard.ticketStatus(token), "WAITING");
    }
}
