package com.queueless.automation.pages;

import java.time.Duration;
import java.util.List;
import java.util.function.Function;

import org.openqa.selenium.By;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import com.queueless.automation.core.Config;

/**
 * Shared behaviour of all page objects.
 *
 * Page Object Model: each screen has one class that knows HOW to find and use
 * its elements; tests only say WHAT the user does. If the screen changes,
 * only its page class is edited.
 *
 * Elements are found by the data-testid attribute the developers added for
 * testing. Unlike CSS classes or visible text, it does not change when the
 * design or wording changes.
 *
 * Every wait here is an EXPLICIT wait: it polls until a stated condition is
 * true, or fails after the timeout. No Thread.sleep and no implicit wait.
 */
public abstract class BasePage {

    protected final WebDriver driver;
    protected final WebDriverWait wait;

    protected BasePage(WebDriver driver) {
        this.driver = driver;
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(Config.timeoutSeconds()));
        // The screens redraw every few seconds, so an element found a moment ago
        // can be replaced. Ignoring "stale" errors makes the wait look again.
        this.wait.ignoring(StaleElementReferenceException.class);
    }

    protected static By testId(String id) {
        return By.cssSelector("[data-testid='" + id + "']");
    }

    protected WebElement visible(By locator) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
    }

    protected void click(By locator) {
        wait.until(ExpectedConditions.elementToBeClickable(locator)).click();
    }

    protected void type(By locator, String text) {
        WebElement field = visible(locator);
        field.clear();
        field.sendKeys(text);
    }

    protected String textOf(By locator) {
        return wait.until(d -> d.findElement(locator).getText().trim());
    }

    protected boolean isPresent(By locator) {
        return !driver.findElements(locator).isEmpty();
    }

    protected void waitUntilGone(By locator) {
        wait.until(ExpectedConditions.invisibilityOfElementLocated(locator));
    }

    /** Waits until the function returns true, with a readable message if it never does. */
    protected void waitFor(String what, Function<WebDriver, Boolean> condition) {
        wait.withMessage("Timed out waiting for: " + what).until(condition);
    }

    public void waitForUrlEnding(String path) {
        wait.withMessage("Expected the address to end with " + path + " but it is " + driver.getCurrentUrl())
                .until(d -> d.getCurrentUrl().endsWith(path));
    }

    public String currentPath() {
        return driver.getCurrentUrl().replace(Config.baseUrl(), "");
    }

    // ---- parts that appear on every screen ----

    /** Waits for a pop-up message containing the text. */
    public boolean waitForToast(String text) {
        waitFor("a message containing \"" + text + "\"", d -> {
            List<WebElement> toasts = d.findElements(testId("toast-message"));
            return toasts.stream().anyMatch(t -> t.getText().contains(text));
        });
        return true;
    }

    public String userName() {
        return textOf(testId("user-name"));
    }

    public String userRole() {
        return textOf(testId("user-role"));
    }

    public LoginPage logout() {
        click(testId("logout-btn"));
        LoginPage login = new LoginPage(driver);
        login.waitUntilLoaded();
        return login;
    }

    public String confirmDialogMessage() {
        return textOf(testId("confirm-message"));
    }

    public void acceptConfirmDialog() {
        click(testId("confirm-yes"));
        waitUntilGone(testId("confirm-dialog"));
    }

    public void dismissConfirmDialog() {
        click(testId("confirm-no"));
        waitUntilGone(testId("confirm-dialog"));
    }
}
