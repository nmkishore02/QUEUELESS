package com.queueless.automation.core;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.openqa.selenium.json.Json;

/**
 * Talks to the REST API directly to PREPARE and CLEAN test data.
 *
 * A UI test should use the browser only for the behaviour it is checking.
 * Creating three customers through the registration screen just to test the
 * queue position would be slow and would fail for unrelated reasons, so
 * preconditions are set up through the API instead.
 */
public class ApiClient {

    private static final Json JSON = new Json();
    private final HttpClient http = HttpClient.newHttpClient();
    private String adminToken;

    /** A customer created for one test. */
    public record Customer(String fullName, String email, String password, String jwt) {
    }

    public Customer createCustomer(String fullName) {
        String email = "sel." + System.nanoTime() + "@test.local";
        String password = Config.customerPassword();
        send("POST", "/api/auth/register", null,
                Map.of("fullName", fullName, "email", email, "password", password), 201);
        return new Customer(fullName, email, password, login(email, password));
    }

    public String login(String email, String password) {
        Map<String, Object> body = asMap(send("POST", "/api/auth/login", null,
                Map.of("email", email, "password", password), 200));
        return (String) body.get("token");
    }

    public long serviceId(String code) {
        for (Map<String, Object> service : asList(send("GET", "/api/admin/services", adminToken(), null, 200))) {
            if (code.equals(service.get("code"))) {
                return ((Number) service.get("id")).longValue();
            }
        }
        throw new IllegalStateException("No service with code " + code);
    }

    /** Takes a token for the customer and returns its number, e.g. "B-004". */
    public Map<String, Object> generateToken(Customer customer, String serviceCode) {
        return asMap(send("POST", "/api/tokens", customer.jwt(), Map.of("serviceId", serviceId(serviceCode)), 201));
    }

    public void cancelToken(Customer customer, Object tokenId) {
        send("PATCH", "/api/tokens/" + id(tokenId) + "/cancel", customer.jwt(), null, 200);
    }

    public Map<String, Object> callNext(String serviceCode) {
        return asMap(send("POST", "/api/admin/services/" + serviceId(serviceCode) + "/call-next", adminToken(), null, 200));
    }

    public void setStatus(Object tokenId, String status) {
        send("PATCH", "/api/admin/tokens/" + id(tokenId) + "/status", adminToken(), Map.of("status", status), 200);
    }

    /**
     * Empties today's queues by cancelling every WAITING or CALLED token, so
     * each test starts from "nobody is waiting" whatever ran before it.
     */
    public void clearActiveTokens() {
        List<Map<String, Object>> active = asList(send("GET", "/api/admin/tokens?status=WAITING&status=CALLED",
                adminToken(), null, 200));
        for (Map<String, Object> token : active) {
            setStatus(token.get("id"), "CANCELLED");
        }
    }

    private String adminToken() {
        if (adminToken == null) {
            adminToken = login(Config.adminEmail(), Config.adminPassword());
        }
        return adminToken;
    }

    private static long id(Object value) {
        return ((Number) value).longValue();
    }

    private String send(String method, String path, String jwt, Object body, int... expectedStatuses) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(Config.apiUrl() + path))
                .header("Content-Type", "application/json");
        if (jwt != null) {
            builder.header("Authorization", "Bearer " + jwt);
        }
        HttpRequest.BodyPublisher publisher = body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(JSON.toJson(body));
        try {
            HttpResponse<String> response = http.send(builder.method(method, publisher).build(),
                    HttpResponse.BodyHandlers.ofString());
            if (!Set.of(box(expectedStatuses)).contains(response.statusCode())) {
                throw new IllegalStateException("Test data setup failed: " + method + " " + path + " returned "
                        + response.statusCode() + " " + response.body());
            }
            return response.body();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot reach the API at " + Config.apiUrl() + ": is the backend running?", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static Integer[] box(int[] values) {
        return java.util.Arrays.stream(values).boxed().toArray(Integer[]::new);
    }

    private static Map<String, Object> asMap(String json) {
        return JSON.toType(json, Json.MAP_TYPE);
    }

    private static List<Map<String, Object>> asList(String json) {
        return JSON.toType(json, Json.LIST_OF_MAPS_TYPE);
    }
}
