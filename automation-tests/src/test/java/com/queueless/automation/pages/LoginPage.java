package com.queueless.automation.pages;

import org.openqa.selenium.WebDriver;

import com.queueless.automation.core.Config;

public class LoginPage extends BasePage {

    public LoginPage(WebDriver driver) {
        super(driver);
    }

    public LoginPage open() {
        driver.get(Config.baseUrl() + "/login");
        return waitUntilLoaded();
    }

    public LoginPage waitUntilLoaded() {
        visible(testId("login-form"));
        return this;
    }

    /** Fills the form and submits. Does not wait for a result: the caller says what it expects next. */
    public LoginPage submit(String email, String password) {
        type(testId("login-email"), email);
        type(testId("login-password"), password);
        click(testId("login-submit"));
        return this;
    }

    public CustomerDashboardPage loginAsCustomer(String email, String password) {
        submit(email, password);
        return new CustomerDashboardPage(driver).waitUntilLoaded();
    }

    public AdminDashboardPage loginAsAdmin() {
        submit(Config.adminEmail(), Config.adminPassword());
        return new AdminDashboardPage(driver).waitUntilLoaded();
    }

    public RegisterPage goToRegister() {
        click(testId("register-link"));
        return new RegisterPage(driver).waitUntilLoaded();
    }

    public String formError() {
        return textOf(testId("login-error"));
    }

    public String emailError() {
        return textOf(testId("login-email-error"));
    }

    public String passwordError() {
        return textOf(testId("login-password-error"));
    }

    public String emailValue() {
        return visible(testId("login-email")).getDomProperty("value");
    }
}
