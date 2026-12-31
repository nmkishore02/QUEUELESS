package com.queueless.automation.pages;

import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.Select;

import com.queueless.automation.core.Config;

public class AdminDashboardPage extends BasePage {

    public AdminDashboardPage(WebDriver driver) {
        super(driver);
    }

    public AdminDashboardPage open() {
        driver.get(Config.baseUrl() + "/admin");
        return this;
    }

    public AdminDashboardPage waitUntilLoaded() {
        visible(testId("admin-dashboard"));
        visible(testId("queue-list"));
        return this;
    }

    // ---- statistics ----

    /** name is one of: waiting, called, completed, cancelled, noshow, total. */
    public int stat(String name) {
        return Integer.parseInt(textOf(testId("stat-" + name)));
    }

    public void waitForStat(String name, int expected) {
        waitFor("statistic '" + name + "' to become " + expected, d -> {
            List<WebElement> found = d.findElements(testId("stat-" + name));
            return !found.isEmpty() && found.get(0).getText().trim().equals(String.valueOf(expected));
        });
    }

    // ---- queues ----

    private static By inQueueCard(String serviceCode, String id) {
        return By.cssSelector("[data-testid='queue-card'][data-service-code='" + serviceCode + "'] [data-testid='"
                + id + "']");
    }

    public int queueWaiting(String serviceCode) {
        return Integer.parseInt(textOf(inQueueCard(serviceCode, "queue-waiting-count")));
    }

    public void waitForQueueWaiting(String serviceCode, int expected) {
        waitFor("waiting count of queue " + serviceCode + " to become " + expected, d -> {
            List<WebElement> found = d.findElements(inQueueCard(serviceCode, "queue-waiting-count"));
            return !found.isEmpty() && found.get(0).getText().trim().equals(String.valueOf(expected));
        });
    }

    public int queueAtCounter(String serviceCode) {
        return Integer.parseInt(textOf(inQueueCard(serviceCode, "queue-called-count")));
    }

    public void callNext(String serviceCode) {
        click(testId("call-next-btn-" + serviceCode));
    }

    public boolean isCallNextEnabled(String serviceCode) {
        return visible(testId("call-next-btn-" + serviceCode)).isEnabled();
    }

    public String callNextButtonText(String serviceCode) {
        return textOf(testId("call-next-btn-" + serviceCode));
    }

    // ---- token table ----

    private static By row(String tokenNumber) {
        return By.cssSelector("[data-testid='admin-token-row'][data-token-number='" + tokenNumber + "']");
    }

    private static By inRow(String tokenNumber, String id) {
        return By.cssSelector("[data-testid='admin-token-row'][data-token-number='" + tokenNumber + "'] [data-testid='"
                + id + "']");
    }

    public void waitForRow(String tokenNumber) {
        visible(row(tokenNumber));
    }

    public boolean hasRow(String tokenNumber) {
        return isPresent(row(tokenNumber));
    }

    public void waitForRowGone(String tokenNumber) {
        waitFor("row " + tokenNumber + " to leave the list", d -> d.findElements(row(tokenNumber)).isEmpty());
    }

    public String rowStatus(String tokenNumber) {
        return wait.until(d -> d.findElement(inRow(tokenNumber, "token-status")).getDomAttribute("data-status"));
    }

    public void waitForRowStatus(String tokenNumber, String status) {
        waitFor("row " + tokenNumber + " to show " + status, d -> {
            List<WebElement> found = d.findElements(inRow(tokenNumber, "token-status"));
            return !found.isEmpty() && status.equals(found.get(0).getDomAttribute("data-status"));
        });
    }

    public String rowCustomerName(String tokenNumber) {
        return textOf(inRow(tokenNumber, "row-customer-name"));
    }

    public List<String> rowTokenNumbers() {
        return driver.findElements(testId("admin-token-row")).stream()
                .map(r -> r.getDomAttribute("data-token-number")).toList();
    }

    /** The action buttons shown on a row, e.g. [Complete, No show, Cancel]. */
    public List<String> rowActions(String tokenNumber) {
        return wait.until(d -> d.findElements(By.cssSelector(
                "[data-testid='admin-token-row'][data-token-number='" + tokenNumber + "'] button"))
                .stream().map(b -> b.getText().trim()).toList());
    }

    public void complete(String tokenNumber) {
        click(inRow(tokenNumber, "complete-btn"));
    }

    /** Opens the confirm dialog. */
    public void clickNoShow(String tokenNumber) {
        click(inRow(tokenNumber, "noshow-btn"));
        visible(testId("confirm-dialog"));
    }

    /** Opens the confirm dialog. */
    public void clickCancel(String tokenNumber) {
        click(inRow(tokenNumber, "cancel-btn"));
        visible(testId("confirm-dialog"));
    }

    // ---- filters ----

    public void filterByServiceName(String serviceName) {
        new Select(visible(testId("filter-service"))).selectByVisibleText(serviceName);
    }

    /** value is one of: ACTIVE, ALL, WAITING, CALLED, COMPLETED, CANCELLED, NO_SHOW. */
    public void filterByStatus(String value) {
        new Select(visible(testId("filter-status"))).selectByValue(value);
    }

    public String emptyTableMessage() {
        return textOf(testId("admin-no-tokens"));
    }
}
