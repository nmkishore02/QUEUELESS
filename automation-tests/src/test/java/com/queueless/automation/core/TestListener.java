package com.queueless.automation.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.testng.ISuite;
import org.testng.ISuiteListener;
import org.testng.ITestListener;
import org.testng.ITestResult;

import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.MediaEntityBuilder;

/**
 * TestNG calls these methods as tests start and finish. The listener writes
 * each result into the Extent report and, when a test fails, saves a
 * screenshot of the browser at that moment. It is registered in testng.xml.
 */
public class TestListener implements ITestListener, ISuiteListener {

    private static final ThreadLocal<ExtentTest> CURRENT = new ThreadLocal<>();

    @Override
    public void onTestStart(ITestResult result) {
        String name = result.getMethod().getMethodName();
        Object[] parameters = result.getParameters();
        if (parameters.length > 0) {
            name += " [" + parameters[0] + "]";
        }
        ExtentTest test = ExtentManager.get().createTest(name, result.getMethod().getDescription());
        test.assignCategory(result.getTestClass().getRealClass().getSimpleName());
        for (String group : result.getMethod().getGroups()) {
            test.assignCategory(group);
        }
        CURRENT.set(test);
    }

    @Override
    public void onTestSuccess(ITestResult result) {
        CURRENT.get().pass("Passed");
    }

    @Override
    public void onTestFailure(ITestResult result) {
        ExtentTest test = CURRENT.get();
        test.fail(result.getThrowable());
        String screenshot = takeScreenshot(result.getMethod().getMethodName());
        if (screenshot != null) {
            test.fail("Browser at the moment of failure",
                    MediaEntityBuilder.createScreenCaptureFromPath(screenshot).build());
        }
    }

    @Override
    public void onTestSkipped(ITestResult result) {
        ExtentTest test = CURRENT.get();
        if (test == null) {   // skipped before it started, e.g. a failed @BeforeMethod
            test = ExtentManager.get().createTest(result.getMethod().getMethodName());
        }
        test.skip(result.getThrowable() == null ? "Skipped" : result.getThrowable().toString());
    }

    @Override
    public void onFinish(ISuite suite) {
        ExtentManager.get().flush();   // writes the HTML file
    }

    /** Saves reports/screenshots/<test>-<time>.png and returns the path relative to the report. */
    private String takeScreenshot(String testName) {
        WebDriver driver = DriverFactory.get();
        if (driver == null) {
            return null;
        }
        try {
            byte[] png = ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
            String file = "screenshots/" + testName + "-" + System.currentTimeMillis() + ".png";
            Path target = Path.of(ExtentManager.REPORT_DIR, file);
            Files.createDirectories(target.getParent());
            Files.write(target, png);
            return file;
        } catch (IOException | RuntimeException e) {
            return null;   // a screenshot problem must not hide the real failure
        }
    }
}
