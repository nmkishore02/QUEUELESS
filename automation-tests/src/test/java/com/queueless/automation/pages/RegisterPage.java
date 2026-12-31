package com.queueless.automation.pages;

import org.openqa.selenium.WebDriver;

import com.queueless.automation.core.Config;

public class RegisterPage extends BasePage {

    public RegisterPage(WebDriver driver) {
        super(driver);
    }

    public RegisterPage open() {
        driver.get(Config.baseUrl() + "/register");
        return waitUntilLoaded();
    }

    public RegisterPage waitUntilLoaded() {
        visible(testId("register-form"));
        return this;
    }

    public RegisterPage submit(String fullName, String email, String phone, String password, String confirm) {
        type(testId("register-fullname"), fullName);
        type(testId("register-email"), email);
        type(testId("register-phone"), phone);
        type(testId("register-password"), password);
        type(testId("register-confirm"), confirm);
        click(testId("register-submit"));
        return this;
    }

    /** field is one of: fullname, email, phone, password, confirm. */
    public String fieldError(String field) {
        return textOf(testId("register-" + field + "-error"));
    }

    public boolean hasFieldError(String field) {
        return isPresent(testId("register-" + field + "-error"));
    }

    public String formError() {
        return textOf(testId("register-error"));
    }
}
