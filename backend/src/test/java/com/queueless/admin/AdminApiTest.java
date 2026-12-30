package com.queueless.admin;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.queueless.entity.Role;
import com.queueless.entity.ServiceEntity;
import com.queueless.entity.Token;
import com.queueless.entity.TokenStatus;
import com.queueless.entity.User;
import com.queueless.repository.ServiceRepository;
import com.queueless.repository.TokenRepository;
import com.queueless.repository.UserRepository;
import com.queueless.security.JwtService;
import com.queueless.service.TokenService;

/** Admin queue API through MockMvc against MySQL, rolled back after each test. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private ServiceRepository serviceRepository;
    @Autowired private TokenRepository tokenRepository;
    @Autowired private TokenService tokenService;
    @Autowired private JwtService jwtService;
    @Autowired private Clock clock;

    private ServiceEntity service;
    private User admin;
    private User alice;
    private User bob;
    private User carol;

    @BeforeEach
    void setUp() {
        service = serviceRepository.saveAndFlush(newService());
        admin = newUser(Role.ADMIN, "Counter Admin");
        alice = newUser(Role.CUSTOMER, "Alice");
        bob = newUser(Role.CUSTOMER, "Bob");
        carol = newUser(Role.CUSTOMER, "Carol");
    }

    // ---------- helpers ----------

    private static String unique() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private static String letters() {
        // 5 random letters: service codes must be letters only.
        return UUID.randomUUID().toString().replaceAll("[^a-f]", "").concat("abcde").substring(0, 5).toUpperCase()
                .replace('A', 'Q').replace('B', 'X').replace('C', 'Z').replace('D', 'W');
    }

    private ServiceEntity newService() {
        return new ServiceEntity("Admin Test " + unique(), letters(), "test", 10);
    }

    private User newUser(Role role, String name) {
        return userRepository.saveAndFlush(new User(name, name.toLowerCase().replace(' ', '-') + "-" + unique()
                + "@test.local", "9000000000", "hash", role));
    }

    private MockHttpServletRequestBuilder as(User user, MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateToken(user));
    }

    private long take(User customer) {
        return tokenService.generateToken(customer.getId(), service.getId()).id();
    }

    private ResultActions callNext(Long serviceId) throws Exception {
        return mockMvc.perform(as(admin, post("/api/admin/services/" + serviceId + "/call-next")));
    }

    private ResultActions setStatus(long tokenId, String status) throws Exception {
        return mockMvc.perform(as(admin, patch("/api/admin/tokens/" + tokenId + "/status"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"" + status + "\"}"));
    }

    private TokenStatus statusOf(long tokenId) {
        return tokenRepository.findById(tokenId).orElseThrow().getStatus();
    }

    // ---------- access control ----------

    @Test
    void everyAdminEndpointRejectsCustomersWith403AndAnonymousWith401() throws Exception {
        long token = take(alice);
        String[] gets = {"/api/admin/tokens", "/api/admin/stats", "/api/admin/services",
                "/api/admin/tokens/" + token + "/history"};
        for (String url : gets) {
            mockMvc.perform(as(alice, get(url))).andExpect(status().isForbidden());
            mockMvc.perform(get(url)).andExpect(status().isUnauthorized());
        }
        mockMvc.perform(as(alice, post("/api/admin/services/" + service.getId() + "/call-next")))
                .andExpect(status().isForbidden());
        mockMvc.perform(as(alice, patch("/api/admin/tokens/" + token + "/status"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"COMPLETED\"}"))
                .andExpect(status().isForbidden());
        assertEquals(TokenStatus.WAITING, statusOf(token));
    }

    // ---------- listing ----------

    @Test
    void listShowsTodaysActiveTokensInQueueOrderWithCustomerDetails() throws Exception {
        long a = take(alice);
        long b = take(bob);
        long c = take(carol);
        tokenService.cancelMyToken(bob.getId(), b);

        mockMvc.perform(as(admin, get("/api/admin/tokens").param("serviceId", service.getId().toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].id", contains((int) a, (int) c)))
                .andExpect(jsonPath("$[0].tokenNumber", is(service.getCode() + "-001")))
                .andExpect(jsonPath("$[0].customerName", is("Alice")))
                .andExpect(jsonPath("$[0].customerEmail", is(alice.getEmail())))
                .andExpect(jsonPath("$[0].status", is("WAITING")));
    }

    @Test
    void listCanFilterByStatusAndDate() throws Exception {
        take(alice);
        long b = take(bob);
        tokenService.cancelMyToken(bob.getId(), b);
        String serviceId = service.getId().toString();

        mockMvc.perform(as(admin, get("/api/admin/tokens").param("serviceId", serviceId).param("status", "CANCELLED")))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is((int) b)));
        mockMvc.perform(as(admin, get("/api/admin/tokens").param("serviceId", serviceId)
                        .param("status", "WAITING").param("status", "CANCELLED")))
                .andExpect(jsonPath("$", hasSize(2)));
        mockMvc.perform(as(admin, get("/api/admin/tokens").param("serviceId", serviceId)
                        .param("date", LocalDate.now(clock).minusDays(1).toString())))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void listWithInvalidFilterValuesReturns400() throws Exception {
        mockMvc.perform(as(admin, get("/api/admin/tokens").param("status", "SLEEPING")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(as(admin, get("/api/admin/tokens").param("date", "30-12-2026")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(as(admin, get("/api/admin/tokens").param("serviceId", "abc")))
                .andExpect(status().isBadRequest());
    }

    // ---------- call next ----------

    @Test
    void callNextTakesLowestWaitingNumberEachTime() throws Exception {
        long a = take(alice);
        long b = take(bob);
        long c = take(carol);

        callNext(service.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) a)))
                .andExpect(jsonPath("$.status", is("CALLED")))
                .andExpect(jsonPath("$.calledAt", notNullValue()));
        callNext(service.getId()).andExpect(jsonPath("$.id", is((int) b)));
        callNext(service.getId()).andExpect(jsonPath("$.id", is((int) c)));
    }

    @Test
    void callNextSkipsCancelledTokens() throws Exception {
        long a = take(alice);
        long b = take(bob);
        tokenService.cancelMyToken(alice.getId(), a);

        callNext(service.getId()).andExpect(jsonPath("$.id", is((int) b)));
    }

    @Test
    void callNextOnEmptyQueueReturns404() throws Exception {
        callNext(service.getId())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", is("No customers are waiting for this service")));
    }

    @Test
    void callNextAfterEveryoneCalledReturns404() throws Exception {
        take(alice);
        callNext(service.getId()).andExpect(status().isOk());

        callNext(service.getId()).andExpect(status().isNotFound());
    }

    @Test
    void callNextForUnknownServiceReturns404() throws Exception {
        callNext(999_999_999L).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", is("Service not found")));
    }

    @Test
    void callNextIgnoresTokensFromEarlierDays() throws Exception {
        tokenRepository.saveAndFlush(new Token(alice, service, LocalDate.now(clock).minusDays(1), 1,
                service.getCode() + "-001"));

        callNext(service.getId()).andExpect(status().isNotFound());
    }

    @Test
    void customerSeesPositionZeroAfterBeingCalledAndOthersMoveUp() throws Exception {
        long a = take(alice);
        long b = take(bob);
        callNext(service.getId());

        mockMvc.perform(as(alice, get("/api/tokens/" + a)))
                .andExpect(jsonPath("$.status", is("CALLED"))).andExpect(jsonPath("$.position", is(0)));
        mockMvc.perform(as(bob, get("/api/tokens/" + b)))
                .andExpect(jsonPath("$.position", is(1))).andExpect(jsonPath("$.estimatedWaitMinutes", is(0)));
    }

    // ---------- status updates / state machine ----------

    @Test
    void calledTokenCanBeCompleted() throws Exception {
        long a = take(alice);
        callNext(service.getId());

        setStatus(a, "COMPLETED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("COMPLETED")))
                .andExpect(jsonPath("$.completedAt", notNullValue()));
    }

    @Test
    void calledTokenCanBeMarkedNoShowOrCancelled() throws Exception {
        long a = take(alice);
        long b = take(bob);
        callNext(service.getId());
        callNext(service.getId());

        setStatus(a, "NO_SHOW").andExpect(status().isOk()).andExpect(jsonPath("$.status", is("NO_SHOW")));
        setStatus(b, "CANCELLED").andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("CANCELLED")))
                .andExpect(jsonPath("$.cancelledAt", notNullValue()));
    }

    @Test
    void adminCanCancelWaitingToken() throws Exception {
        long a = take(alice);

        setStatus(a, "CANCELLED").andExpect(status().isOk()).andExpect(jsonPath("$.status", is("CANCELLED")));
    }

    @Test
    void waitingTokenCannotBeCompletedOrMarkedNoShow() throws Exception {
        long a = take(alice);

        setStatus(a, "COMPLETED").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", is("A WAITING token cannot be changed to COMPLETED")));
        setStatus(a, "NO_SHOW").andExpect(status().isConflict());
        assertEquals(TokenStatus.WAITING, statusOf(a));
    }

    @Test
    void tokenCannotBeCalledThroughStatusEndpoint() throws Exception {
        take(alice);
        long b = take(bob);

        setStatus(b, "CALLED").andExpect(status().isConflict());
        assertEquals(TokenStatus.WAITING, statusOf(b));
    }

    @Test
    void finishedTokenCannotBeChangedAgain() throws Exception {
        long a = take(alice);
        callNext(service.getId());
        setStatus(a, "COMPLETED").andExpect(status().isOk());

        setStatus(a, "CANCELLED").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", is("A COMPLETED token cannot be changed to CANCELLED")));
        setStatus(a, "COMPLETED").andExpect(status().isConflict());
        setStatus(a, "WAITING").andExpect(status().isConflict());
        assertEquals(TokenStatus.COMPLETED, statusOf(a));
    }

    @Test
    void statusUpdateWithBadInputReturns400AndUnknownTokenReturns404() throws Exception {
        long a = take(alice);

        setStatus(a, "FLYING").andExpect(status().isBadRequest());
        mockMvc.perform(as(admin, patch("/api/admin/tokens/" + a + "/status"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.status", is("Status is required")));
        setStatus(999_999_999L, "CANCELLED").andExpect(status().isNotFound());
    }

    @Test
    void customerCanTakeNewTokenAfterCompletion() throws Exception {
        long a = take(alice);
        callNext(service.getId());
        setStatus(a, "COMPLETED");

        mockMvc.perform(as(alice, post("/api/tokens")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceId\": " + service.getId() + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tokenNumber", is(service.getCode() + "-002")));
    }

    // ---------- history ----------

    @Test
    void historyListsEveryChangeInOrderWithWhoDidIt() throws Exception {
        long a = take(alice);
        callNext(service.getId());
        mockMvc.perform(as(admin, patch("/api/admin/tokens/" + a + "/status"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"COMPLETED\", \"note\": \"Documents verified\"}"));

        mockMvc.perform(as(admin, get("/api/admin/tokens/" + a + "/history")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].fromStatus", nullValue()))
                .andExpect(jsonPath("$[0].toStatus", is("WAITING")))
                .andExpect(jsonPath("$[0].changedBy", is("Alice")))
                .andExpect(jsonPath("$[1].fromStatus", is("WAITING")))
                .andExpect(jsonPath("$[1].toStatus", is("CALLED")))
                .andExpect(jsonPath("$[1].changedBy", is("Counter Admin")))
                .andExpect(jsonPath("$[2].toStatus", is("COMPLETED")))
                .andExpect(jsonPath("$[2].note", is("Documents verified")));
        mockMvc.perform(as(admin, get("/api/admin/tokens/999999999/history"))).andExpect(status().isNotFound());
    }

    // ---------- statistics ----------

    @Test
    void statsForServiceMatchManualCounts() throws Exception {
        User dave = newUser(Role.CUSTOMER, "Dave");
        User erin = newUser(Role.CUSTOMER, "Erin");
        long a = take(alice);   // will be COMPLETED
        long b = take(bob);     // will be NO_SHOW
        long c = take(carol);   // will stay CALLED
        long d = take(dave);    // will be CANCELLED
        take(erin);             // stays WAITING
        tokenService.cancelMyToken(dave.getId(), d);
        callNext(service.getId());
        callNext(service.getId());
        callNext(service.getId());
        setStatus(a, "COMPLETED");
        setStatus(b, "NO_SHOW");

        String row = "$.services[?(@.serviceId == " + service.getId() + ")]";
        mockMvc.perform(as(admin, get("/api/admin/stats")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date", is(LocalDate.now(clock).toString())))
                .andExpect(jsonPath(row + ".totalTokens").value(5))
                .andExpect(jsonPath(row + ".waiting").value(1))
                .andExpect(jsonPath(row + ".called").value(1))
                .andExpect(jsonPath(row + ".completed").value(1))
                .andExpect(jsonPath(row + ".cancelled").value(1))
                .andExpect(jsonPath(row + ".noShow").value(1))
                .andExpect(jsonPath("$.averageWaitMinutes", notNullValue()))
                .andExpect(jsonPath("$.averageServiceMinutes", notNullValue()));
        assertEquals(TokenStatus.CALLED, statusOf(c));
    }

    @Test
    void statsAveragesAreCalculatedFromTimestamps() throws Exception {
        // A day in the past that no other data uses, so the averages are exact.
        LocalDate day = LocalDate.of(2001, 1, 1);
        Instant created = Instant.parse("2001-01-01T04:00:00Z");
        Token first = new Token(alice, service, day, 1, service.getCode() + "-001");
        first.setStatus(TokenStatus.COMPLETED);
        first.setCalledAt(created.plusSeconds(10 * 60));       // waited 10 min
        first.setCompletedAt(created.plusSeconds(16 * 60));    // served 6 min
        Token second = new Token(bob, service, day, 2, service.getCode() + "-002");
        second.setStatus(TokenStatus.COMPLETED);
        second.setCalledAt(created.plusSeconds(20 * 60));      // waited 20 min
        second.setCompletedAt(created.plusSeconds(24 * 60));   // served 4 min
        for (Token token : new Token[] {first, second}) {
            var field = Token.class.getDeclaredField("createdAt");
            field.setAccessible(true);
            field.set(token, created);
            tokenRepository.saveAndFlush(token);
        }

        mockMvc.perform(as(admin, get("/api/admin/stats").param("date", "2001-01-01")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTokens", is(2)))
                .andExpect(jsonPath("$.completed", is(2)))
                .andExpect(jsonPath("$.averageWaitMinutes", is(15.0)))
                .andExpect(jsonPath("$.averageServiceMinutes", is(5.0)));
    }

    @Test
    void statsForDayWithoutTokensReturnsZerosAndNullAverages() throws Exception {
        mockMvc.perform(as(admin, get("/api/admin/stats").param("date", "1999-01-01")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTokens", is(0)))
                .andExpect(jsonPath("$.averageWaitMinutes", nullValue()))
                .andExpect(jsonPath("$.averageServiceMinutes", nullValue()));
    }

    // ---------- service management ----------

    private String serviceBody(String name, String code, Object minutes, Boolean active) {
        return "{\"name\": \"%s\", \"code\": \"%s\", \"description\": \"d\", \"avgServiceMinutes\": %s%s}"
                .formatted(name, code, minutes, active == null ? "" : ", \"active\": " + active);
    }

    @Test
    void createServiceReturns201AndCustomersCanQueueForIt() throws Exception {
        String name = "New Desk " + unique();
        String code = letters();

        mockMvc.perform(as(admin, post("/api/admin/services")).contentType(MediaType.APPLICATION_JSON)
                        .content(serviceBody(name, code.toLowerCase(), 7, null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.code", is(code)))        // stored in upper case
                .andExpect(jsonPath("$.avgServiceMinutes", is(7)))
                .andExpect(jsonPath("$.active", is(true)));
        mockMvc.perform(as(alice, get("/api/services")))
                .andExpect(jsonPath("$[?(@.code == '" + code + "')].name").value(name));
    }

    @Test
    void createServiceWithDuplicateNameOrCodeReturns409() throws Exception {
        mockMvc.perform(as(admin, post("/api/admin/services")).contentType(MediaType.APPLICATION_JSON)
                        .content(serviceBody(service.getName().toUpperCase(), letters(), 5, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", is("A service with this name already exists")));
        mockMvc.perform(as(admin, post("/api/admin/services")).contentType(MediaType.APPLICATION_JSON)
                        .content(serviceBody("Other " + unique(), service.getCode(), 5, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", is("A service with this code already exists")));
    }

    @Test
    void createServiceWithInvalidFieldsReturns400() throws Exception {
        mockMvc.perform(as(admin, post("/api/admin/services")).contentType(MediaType.APPLICATION_JSON)
                        .content(serviceBody("X", "TOOLONG1", 0, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.code", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.avgServiceMinutes", notNullValue()));
        mockMvc.perform(as(admin, post("/api/admin/services")).contentType(MediaType.APPLICATION_JSON)
                        .content(serviceBody("Valid Name", "OK", 241, null)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateServiceChangesFieldsAndDeactivatingHidesItFromCustomers() throws Exception {
        String newName = "Renamed " + unique();

        mockMvc.perform(as(admin, put("/api/admin/services/" + service.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(serviceBody(newName, service.getCode(), 25, false)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is(newName)))
                .andExpect(jsonPath("$.avgServiceMinutes", is(25)))
                .andExpect(jsonPath("$.active", is(false)));

        mockMvc.perform(as(alice, get("/api/services")))
                .andExpect(jsonPath("$[?(@.id == " + service.getId() + ")]").isEmpty());
        mockMvc.perform(as(admin, get("/api/admin/services")))
                .andExpect(jsonPath("$[?(@.id == " + service.getId() + ")].active").value(false));
        mockMvc.perform(as(alice, post("/api/tokens")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceId\": " + service.getId() + "}"))
                .andExpect(status().isConflict());
    }

    @Test
    void updateServiceKeepingOwnNameIsAllowedButTakingAnothersIs409AndUnknownIs404() throws Exception {
        ServiceEntity other = serviceRepository.saveAndFlush(newService());

        mockMvc.perform(as(admin, put("/api/admin/services/" + service.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(serviceBody(service.getName(), service.getCode(), 12, null)))
                .andExpect(status().isOk());
        mockMvc.perform(as(admin, put("/api/admin/services/" + service.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(serviceBody(other.getName(), service.getCode(), 12, null)))
                .andExpect(status().isConflict());
        mockMvc.perform(as(admin, put("/api/admin/services/999999999")).contentType(MediaType.APPLICATION_JSON)
                        .content(serviceBody("Whatever " + unique(), letters(), 12, null)))
                .andExpect(status().isNotFound());
    }
}
