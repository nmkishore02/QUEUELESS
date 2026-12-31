package com.queueless.automation.core;

import org.openqa.selenium.WebDriver;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;

import com.queueless.automation.pages.LoginPage;

/**
 * Parent of every test class. TestNG runs @BeforeMethod before EACH test and
 * @AfterMethod after it, so every test gets a brand-new browser with no
 * leftover login: tests stay independent and can run in any order.
 */
public abstract class BaseTest {

    protected WebDriver driver;
    protected final ApiClient api = new ApiClient();

    @BeforeMethod(alwaysRun = true)
    public void startBrowser() {
        driver = DriverFactory.start();
    }

    /** alwaysRun: the browser is closed even when the test failed. The listener's screenshot is taken before this. */
    @AfterMethod(alwaysRun = true)
    public void closeBrowser() {
        DriverFactory.quit();
    }

    protected LoginPage openLoginPage() {
        return new LoginPage(driver).open();
    }
}
