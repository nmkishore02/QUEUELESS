package com.queueless.automation.core;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.reporter.ExtentSparkReporter;
import com.aventstack.extentreports.reporter.configuration.Theme;

/** One ExtentReports instance for the whole run (a singleton), writing reports/extent-report.html. */
public final class ExtentManager {

    public static final String REPORT_DIR = "reports";
    private static ExtentReports extent;

    private ExtentManager() {
    }

    public static synchronized ExtentReports get() {
        if (extent == null) {
            ExtentSparkReporter spark = new ExtentSparkReporter(REPORT_DIR + "/extent-report.html");
            spark.config().setDocumentTitle("QUEUELESS UI test report");
            spark.config().setReportName("QUEUELESS – Selenium + TestNG");
            spark.config().setTheme(Theme.STANDARD);
            extent = new ExtentReports();
            extent.attachReporter(spark);
            extent.setSystemInfo("Application", Config.baseUrl());
            extent.setSystemInfo("Browser", Config.get("browser") + (Config.headless() ? " (headless)" : ""));
            extent.setSystemInfo("Java", System.getProperty("java.version"));
            extent.setSystemInfo("OS", System.getProperty("os.name"));
        }
        return extent;
    }
}
