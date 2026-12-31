package com.queueless.automation.tests;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import com.queueless.automation.core.ApiClient;
import com.queueless.automation.core.BaseTest;
import com.queueless.automation.core.Config;
import com.queueless.automation.pages.LoginPage;
import com.queueless.automation.pages.RegisterPage;

public class RegistrationTest extends BaseTest {

    private static final String PASSWORD = Config.customerPassword();

    private static String newEmail() {
        return "sel.reg." + System.nanoTime() + "@test.local";
    }

    @Test(groups = {"smoke", "regression"},
            description = "A visitor can register and is taken to Login with the email filled in")
    public void validRegistrationLeadsToLogin() {
        String email = newEmail();
        RegisterPage register = new RegisterPage(driver).open();

        register.submit("Selenium Customer", email, "9876543210", PASSWORD, PASSWORD);

        LoginPage login = new LoginPage(driver).waitUntilLoaded();
        assertTrue(login.waitForToast("Account created"));
        assertEquals(login.emailValue(), email, "email pre-filled on the login form");

        // The real proof that the account exists: it can log in.
        assertEquals(login.loginAsCustomer(email, PASSWORD).userName(), "Selenium Customer");
    }

    @Test(groups = "regression", description = "Submitting an empty form shows a message on each required field")
    public void emptyFormShowsRequiredMessages() {
        RegisterPage register = new RegisterPage(driver).open();

        register.submit("", "", "", "", "");

        assertEquals(register.fieldError("fullname"), "Full name is required");
        assertEquals(register.fieldError("email"), "Email is required");
        assertEquals(register.fieldError("password"), "Password is required");
        assertEquals(register.fieldError("confirm"), "Please confirm your password");
        assertTrue(register.currentPath().startsWith("/register"), "stays on the register page");
    }

    /**
     * A DataProvider feeds one test method many rows of data. TestNG runs the
     * method once per row and reports each run separately (data-driven testing).
     * Columns: case name, full name, email, phone, password, confirm, field with the error, message.
     */
    @DataProvider(name = "invalidRegistrations")
    public Object[][] invalidRegistrations() {
        return new Object[][] {
            {"email without domain", "Asha Rao", "asha@", "", PASSWORD, PASSWORD, "email", "Enter a valid email address"},
            {"password too short", "Asha Rao", "asha@test.local", "", "Ab1", "Ab1", "password", "Password must be 8 to 72 characters"},
            {"password without a digit", "Asha Rao", "asha@test.local", "", "abcdefgh", "abcdefgh", "password", "Password must contain at least one letter and one digit"},
            {"passwords differ", "Asha Rao", "asha@test.local", "", PASSWORD, "Passw0rd2", "confirm", "Passwords do not match"},
            {"phone with 5 digits", "Asha Rao", "asha@test.local", "98765", PASSWORD, PASSWORD, "phone", "Phone must be exactly 10 digits"},
            {"one-letter name", "A", "asha@test.local", "", PASSWORD, PASSWORD, "fullname", "Full name must be 2 to 100 characters"},
        };
    }

    @Test(groups = "regression", dataProvider = "invalidRegistrations",
            description = "Each invalid value is rejected with a message on the right field")
    public void invalidValueIsRejected(String caseName, String fullName, String email, String phone, String password,
            String confirm, String errorField, String expectedMessage) {
        RegisterPage register = new RegisterPage(driver).open();

        register.submit(fullName, email, phone, password, confirm);

        assertEquals(register.fieldError(errorField), expectedMessage, caseName);
        assertTrue(register.currentPath().startsWith("/register"), "stays on the register page");
    }

    @Test(groups = "regression", description = "An email that is already registered is refused, whatever its letter case")
    public void duplicateEmailIsRejected() {
        ApiClient.Customer existing = api.createCustomer("Existing Customer");   // precondition through the API
        RegisterPage register = new RegisterPage(driver).open();

        register.submit("Someone Else", existing.email().toUpperCase(), "", PASSWORD, PASSWORD);

        assertEquals(register.formError(), "An account with this email already exists");
    }
}
