package com.queueless.automation.core;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Reads test settings. Order of precedence, highest first:
 * 1. -Dname=value on the command line, 2. config.properties.
 * Keeping URLs, browser and credentials out of the test code means the same
 * tests can run against another environment without being edited.
 */
public final class Config {

    private static final Properties FILE = load();
    private static Properties backendLocal;

    private Config() {
    }

    private static Properties load() {
        Properties properties = new Properties();
        try (InputStream in = Config.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (in == null) {
                throw new IllegalStateException("config.properties is missing from src/test/resources");
            }
            properties.load(in);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read config.properties", e);
        }
        return properties;
    }

    public static String get(String key) {
        String value = System.getProperty(key);
        if (value == null || value.isBlank()) {
            value = FILE.getProperty(key, "");
        }
        return value.trim();
    }

    public static String baseUrl() {
        return get("base.url");
    }

    public static String apiUrl() {
        return get("api.url");
    }

    public static boolean headless() {
        return Boolean.parseBoolean(get("headless"));
    }

    public static int timeoutSeconds() {
        return Integer.parseInt(get("timeout.seconds"));
    }

    public static String customerPassword() {
        return get("customer.password");
    }

    public static String adminEmail() {
        return secret("admin.email", "QUEUELESS_ADMIN_EMAIL", "ADMIN_EMAIL");
    }

    public static String adminPassword() {
        return secret("admin.password", "QUEUELESS_ADMIN_PASSWORD", "ADMIN_PASSWORD");
    }

    /** A secret is looked up in: the config/-D value, an environment variable, then the backend's local file. */
    private static String secret(String key, String envName, String backendKey) {
        String value = get(key);
        if (value.isEmpty() && System.getenv(envName) != null) {
            value = System.getenv(envName).trim();
        }
        if (value.isEmpty()) {
            value = backendLocal().getProperty(backendKey, "").trim();
        }
        if (value.isEmpty()) {
            throw new IllegalStateException("No value for " + key + ": set -D" + key + ", the environment variable "
                    + envName + ", or " + backendKey + " in backend/application-local.properties");
        }
        return value;
    }

    private static synchronized Properties backendLocal() {
        if (backendLocal == null) {
            backendLocal = new Properties();
            Path file = Path.of("..", "backend", "application-local.properties");
            if (Files.exists(file)) {
                try (InputStream in = Files.newInputStream(file)) {
                    backendLocal.load(in);
                } catch (IOException e) {
                    throw new IllegalStateException("Could not read " + file, e);
                }
            }
        }
        return backendLocal;
    }
}
