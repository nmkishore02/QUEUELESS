package com.queueless.automation.pages;

import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import com.queueless.automation.core.Config;

public class CustomerDashboardPage extends BasePage {

    public CustomerDashboardPage(WebDriver driver) {
        super(driver);
    }

    public CustomerDashboardPage open() {
        driver.get(Config.baseUrl() + "/dashboard");
        return this;
    }

    public CustomerDashboardPage waitUntilLoaded() {
        visible(testId("customer-dashboard"));
        visible(testId("service-list"));
        return this;
    }

    // ---- services ----

    private static By getTokenButton(String serviceCode) {
        return testId("get-token-btn-" + serviceCode);
    }

    /** Clicks "Get token" and returns the number of the ticket that appears, e.g. "B-001". */
    public String getToken(String serviceCode) {
        int before = driver.findElements(testId("token-ticket")).size();
        click(getTokenButton(serviceCode));
        waitFor("a new ticket to appear", d -> d.findElements(testId("token-ticket")).size() > before);
        waitFor("the Get token button to be disabled", d -> !d.findElement(getTokenButton(serviceCode)).isEnabled());
        return wait.until(d -> d.findElements(testId("token-ticket")).stream()
                .map(t -> t.getDomAttribute("data-token-number"))
                .filter(n -> n.startsWith(serviceCode + "-"))
                .findFirst().orElse(null));
    }

    public boolean isGetTokenEnabled(String serviceCode) {
        return visible(getTokenButton(serviceCode)).isEnabled();
    }

    public String getTokenButtonText(String serviceCode) {
        return textOf(getTokenButton(serviceCode));
    }

    public void waitForGetTokenEnabled(String serviceCode) {
        waitFor("Get token to be enabled for " + serviceCode, d -> d.findElement(getTokenButton(serviceCode)).isEnabled());
    }

    public String serviceWaitingCount(String serviceCode) {
        return textOf(By.cssSelector("[data-testid='service-card'][data-service-code='" + serviceCode
                + "'] [data-testid='service-waiting-count']"));
    }

    // ---- active tickets ----

    private static By ticket(String tokenNumber) {
        return By.cssSelector("[data-testid='token-ticket'][data-token-number='" + tokenNumber + "']");
    }

    private static By inTicket(String tokenNumber, String id) {
        return By.cssSelector("[data-testid='token-ticket'][data-token-number='" + tokenNumber + "'] [data-testid='"
                + id + "']");
    }

    public boolean hasTicket(String tokenNumber) {
        return isPresent(ticket(tokenNumber));
    }

    public int activeTicketCount() {
        return driver.findElements(testId("token-ticket")).size();
    }

    /** The status code held in data-status: WAITING, CALLED, ... */
    public String ticketStatus(String tokenNumber) {
        return wait.until(d -> d.findElement(inTicket(tokenNumber, "token-status")).getDomAttribute("data-status"));
    }

    public String ticketPosition(String tokenNumber) {
        return textOf(inTicket(tokenNumber, "token-position"));
    }

    public String ticketAhead(String tokenNumber) {
        return textOf(inTicket(tokenNumber, "token-ahead"));
    }

    public String ticketWait(String tokenNumber) {
        return textOf(inTicket(tokenNumber, "token-wait"));
    }

    public String ticketTurnMessage(String tokenNumber) {
        return textOf(inTicket(tokenNumber, "token-turn-message"));
    }

    public boolean hasCancelButton(String tokenNumber) {
        return isPresent(inTicket(tokenNumber, "cancel-token-btn"));
    }

    /**
     * The screen refreshes from the server every 5 seconds. These waits let a
     * test say "this value should arrive without reloading the page".
     */
    public void waitForPosition(String tokenNumber, String position) {
        waitFor("position of " + tokenNumber + " to become " + position, d -> {
            List<WebElement> found = d.findElements(inTicket(tokenNumber, "token-position"));
            return !found.isEmpty() && found.get(0).getText().trim().equals(position);
        });
    }

    public void waitForStatus(String tokenNumber, String status) {
        waitFor("status of " + tokenNumber + " to become " + status, d -> {
            List<WebElement> found = d.findElements(inTicket(tokenNumber, "token-status"));
            return !found.isEmpty() && status.equals(found.get(0).getDomAttribute("data-status"));
        });
    }

    public void waitForTicketGone(String tokenNumber) {
        waitFor("ticket " + tokenNumber + " to leave the active list", d -> d.findElements(ticket(tokenNumber)).isEmpty());
    }

    /** Opens the "cancel this token?" dialog; the test then accepts or dismisses it. */
    public void clickCancel(String tokenNumber) {
        click(inTicket(tokenNumber, "cancel-token-btn"));
        visible(testId("confirm-dialog"));
    }

    // ---- history ----

    public String historyStatus(String tokenNumber) {
        By status = By.cssSelector("[data-testid='history-row'][data-token-number='" + tokenNumber
                + "'] [data-testid='token-status']");
        return wait.withMessage(tokenNumber + " did not appear in the history")
                .until(d -> d.findElement(status).getDomAttribute("data-status"));
    }
}
