package com.queueless.automation.tests;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import com.queueless.automation.core.ApiClient;
import com.queueless.automation.core.BaseTest;
import com.queueless.automation.pages.AdminDashboardPage;
import com.queueless.automation.pages.CustomerDashboardPage;
import com.queueless.automation.pages.LoginPage;

public class LoginTest extends BaseTest {

    private ApiClient.Customer customer;

    /** @BeforeClass runs once for the class: one customer is enough because these tests only read it. */
    @BeforeClass(alwaysRun = true)
    public void createCustomer() {
        customer = api.createCustomer("Login Tester");
    }

    @Test(groups = {"smoke", "regression"}, description = "A customer logs in and lands on the customer dashboard")
    public void customerLoginOpensCustomerDashboard() {
        CustomerDashboardPage dashboard = openLoginPage().loginAsCustomer(customer.email(), customer.password());

        assertEquals(dashboard.currentPath(), "/dashboard");
        assertEquals(dashboard.userName(), "Login Tester");
        assertEquals(dashboard.userRole(), "Customer");
    }

    @Test(groups = {"smoke", "regression"}, description = "An administrator logs in and lands on the admin dashboard")
    public void adminLoginOpensAdminDashboard() {
        AdminDashboardPage admin = openLoginPage().loginAsAdmin();

        assertEquals(admin.currentPath(), "/admin");
        assertEquals(admin.userRole(), "Administrator");
    }

    @Test(groups = "regression", description = "A wrong password shows a general error and stays on Login")
    public void wrongPasswordIsRejected() {
        LoginPage login = openLoginPage().submit(customer.email(), "WrongPass1");

        assertEquals(login.formError(), "Invalid email or password");
        assertEquals(login.currentPath(), "/login");
    }

    @Test(groups = "regression",
            description = "An unknown email gets the same message as a wrong password, so emails cannot be guessed")
    public void unknownEmailGetsTheSameMessage() {
        LoginPage login = openLoginPage().submit("nobody.selenium@test.local", customer.password());

        assertEquals(login.formError(), "Invalid email or password");
    }

    @Test(groups = "regression", description = "An empty form shows a message on both fields")
    public void emptyFormShowsRequiredMessages() {
        LoginPage login = openLoginPage().submit("", "");

        assertEquals(login.emailError(), "Email is required");
        assertEquals(login.passwordError(), "Password is required");
    }

    @Test(groups = "regression", description = "Opening the dashboard without logging in sends the visitor to Login")
    public void dashboardNeedsLogin() {
        new CustomerDashboardPage(driver).open();

        new LoginPage(driver).waitUntilLoaded();
        assertEquals(new LoginPage(driver).currentPath(), "/login");
    }

    @Test(groups = "regression", description = "After logging out the dashboard is protected again")
    public void logoutEndsTheSession() {
        CustomerDashboardPage dashboard = openLoginPage().loginAsCustomer(customer.email(), customer.password());

        LoginPage login = dashboard.logout();
        assertTrue(login.waitForToast("logged out"));

        new CustomerDashboardPage(driver).open();
        login.waitUntilLoaded();
        assertEquals(login.currentPath(), "/login");
    }

    @Test(groups = "regression", description = "A customer who opens the admin address is sent back to their own dashboard")
    public void customerCannotOpenAdminPage() {
        openLoginPage().loginAsCustomer(customer.email(), customer.password());

        new AdminDashboardPage(driver).open();

        CustomerDashboardPage dashboard = new CustomerDashboardPage(driver).waitUntilLoaded();
        assertEquals(dashboard.currentPath(), "/dashboard");
    }
}
