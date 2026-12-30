package com.queueless.token;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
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
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.queueless.entity.Role;
import com.queueless.entity.ServiceEntity;
import com.queueless.entity.Token;
import com.queueless.entity.TokenStatus;
import com.queueless.entity.TokenStatusHistory;
import com.queueless.entity.User;
import com.queueless.repository.ServiceRepository;
import com.queueless.repository.TokenRepository;
import com.queueless.repository.TokenStatusHistoryRepository;
import com.queueless.repository.UserRepository;
import com.queueless.security.JwtService;

/**
 * Customer queue API, driven through MockMvc against MySQL, rolled back after
 * each test. Every test uses its own freshly created service, so numbering
 * starts at 001 and existing data cannot interfere.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TokenApiTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private ServiceRepository serviceRepository;
    @Autowired private TokenRepository tokenRepository;
    @Autowired private TokenStatusHistoryRepository historyRepository;
    @Autowired private JwtService jwtService;
    @Autowired private Clock clock;

    private ServiceEntity service;   // 10 minutes per customer
    private User alice;
    private User bob;
    private User carol;

    @BeforeEach
    void setUp() {
        service = serviceRepository.saveAndFlush(newService(10));
        alice = newUser(Role.CUSTOMER);
        bob = newUser(Role.CUSTOMER);
        carol = newUser(Role.CUSTOMER);
    }

    // ---------- helpers ----------

    private static String unique() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private ServiceEntity newService(int avgMinutes) {
        String u = unique();
        return new ServiceEntity("Test Service " + u, u.substring(0, 4).toUpperCase(), "test", avgMinutes);
    }

    private User newUser(Role role) {
        return userRepository.saveAndFlush(
                new User("Test " + role, role.name().toLowerCase() + "-" + unique() + "@test.local", null, "hash", role));
    }

    private String auth(User user) {
        return "Bearer " + jwtService.generateToken(user);
    }

    private ResultActions generate(User user, Long serviceId) throws Exception {
        return mockMvc.perform(post("/api/tokens").header(HttpHeaders.AUTHORIZATION, auth(user))
                .contentType(MediaType.APPLICATION_JSON).content("{\"serviceId\": " + serviceId + "}"));
    }

    private long generateAndGetId(User user) throws Exception {
        String json = generate(user, service.getId()).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private ResultActions view(User user, long tokenId) throws Exception {
        return mockMvc.perform(get("/api/tokens/" + tokenId).header(HttpHeaders.AUTHORIZATION, auth(user)));
    }

    private ResultActions cancel(User user, long tokenId) throws Exception {
        return mockMvc.perform(patch("/api/tokens/" + tokenId + "/cancel").header(HttpHeaders.AUTHORIZATION, auth(user)));
    }

    // ---------- token generation ----------

    @Test
    void generateReturns201WithNumberPositionAndWait() throws Exception {
        generate(alice, service.getId())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.tokenNumber", is(service.getCode() + "-001")))
                .andExpect(jsonPath("$.serviceId", is(service.getId().intValue())))
                .andExpect(jsonPath("$.serviceName", is(service.getName())))
                .andExpect(jsonPath("$.status", is("WAITING")))
                .andExpect(jsonPath("$.queueDate", is(LocalDate.now(clock).toString())))
                .andExpect(jsonPath("$.position", is(1)))
                .andExpect(jsonPath("$.tokensAhead", is(0)))
                .andExpect(jsonPath("$.estimatedWaitMinutes", is(0)));
    }

    @Test
    void customersGetConsecutiveNumbersAndGrowingWait() throws Exception {
        generate(alice, service.getId()).andExpect(jsonPath("$.tokenNumber", is(service.getCode() + "-001")));
        generate(bob, service.getId())
                .andExpect(jsonPath("$.tokenNumber", is(service.getCode() + "-002")))
                .andExpect(jsonPath("$.position", is(2)))
                .andExpect(jsonPath("$.estimatedWaitMinutes", is(10)));
        generate(carol, service.getId())
                .andExpect(jsonPath("$.tokenNumber", is(service.getCode() + "-003")))
                .andExpect(jsonPath("$.position", is(3)))
                .andExpect(jsonPath("$.tokensAhead", is(2)))
                .andExpect(jsonPath("$.estimatedWaitMinutes", is(20)));
    }

    @Test
    void generateWritesHistoryRow() throws Exception {
        long id = generateAndGetId(alice);

        List<TokenStatusHistory> history = historyRepository.findByTokenIdOrderByChangedAtAsc(id);
        assertEquals(1, history.size());
        assertEquals(null, history.get(0).getFromStatus());
        assertEquals(TokenStatus.WAITING, history.get(0).getToStatus());
    }

    @Test
    void secondActiveTokenForSameServiceReturns409() throws Exception {
        generateAndGetId(alice);

        generate(alice, service.getId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", is("You already have an active token for this service")));
        assertEquals(1, tokenRepository.findByUserIdOrderByCreatedAtDesc(alice.getId()).size());
    }

    @Test
    void sameCustomerCanQueueForTwoDifferentServices() throws Exception {
        ServiceEntity other = serviceRepository.saveAndFlush(newService(5));

        generate(alice, service.getId()).andExpect(status().isCreated());
        generate(alice, other.getId())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tokenNumber", is(other.getCode() + "-001")));
    }

    @Test
    void afterCancellingCustomerCanTakeNewTokenWithNextNumber() throws Exception {
        long first = generateAndGetId(alice);
        cancel(alice, first).andExpect(status().isOk());

        generate(alice, service.getId())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tokenNumber", is(service.getCode() + "-002")));
    }

    @Test
    void generateForUnknownServiceReturns404() throws Exception {
        generate(alice, 999_999_999L)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", is("Service not found")));
    }

    @Test
    void generateForInactiveServiceReturns409() throws Exception {
        service.setActive(false);
        serviceRepository.saveAndFlush(service);

        generate(alice, service.getId()).andExpect(status().isConflict());
    }

    @Test
    void generateWithoutServiceIdReturns400() throws Exception {
        mockMvc.perform(post("/api/tokens").header(HttpHeaders.AUTHORIZATION, auth(alice))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.serviceId", is("Service is required")));
    }

    @Test
    void generateWithNegativeOrTextServiceIdReturns400() throws Exception {
        generate(alice, -5L).andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/tokens").header(HttpHeaders.AUTHORIZATION, auth(alice))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"serviceId\": \"abc\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void generateWithoutLoginReturns401() throws Exception {
        mockMvc.perform(post("/api/tokens").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceId\": " + service.getId() + "}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminCannotGenerateCustomerTokenReturns403() throws Exception {
        generate(newUser(Role.ADMIN), service.getId()).andExpect(status().isForbidden());
    }

    @Test
    void tokenLeftFromEarlierDayIsExpiredAndDoesNotBlockNewToken() throws Exception {
        LocalDate yesterday = LocalDate.now(clock).minusDays(1);
        Token stale = tokenRepository.saveAndFlush(new Token(alice, service, yesterday, 7, service.getCode() + "-007"));

        generate(alice, service.getId())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tokenNumber", is(service.getCode() + "-001")));

        assertEquals(TokenStatus.CANCELLED, tokenRepository.findById(stale.getId()).orElseThrow().getStatus());
    }

    // ---------- queue position ----------

    @Test
    void positionMovesUpWhenSomeoneAheadCancels() throws Exception {
        long aliceToken = generateAndGetId(alice);
        long bobToken = generateAndGetId(bob);
        long carolToken = generateAndGetId(carol);

        view(carol, carolToken).andExpect(jsonPath("$.position", is(3)))
                .andExpect(jsonPath("$.estimatedWaitMinutes", is(20)));

        cancel(bob, bobToken).andExpect(status().isOk());

        view(carol, carolToken).andExpect(jsonPath("$.position", is(2)))
                .andExpect(jsonPath("$.tokensAhead", is(1)))
                .andExpect(jsonPath("$.estimatedWaitMinutes", is(10)));
        view(alice, aliceToken).andExpect(jsonPath("$.position", is(1)));
    }

    @Test
    void positionDoesNotChangeWhenSomeoneBehindCancels() throws Exception {
        long aliceToken = generateAndGetId(alice);
        long bobToken = generateAndGetId(bob);

        cancel(bob, bobToken).andExpect(status().isOk());

        view(alice, aliceToken).andExpect(jsonPath("$.position", is(1)));
    }

    @Test
    void calledTokenShowsPositionZeroAndStopsCountingAhead() throws Exception {
        long aliceToken = generateAndGetId(alice);
        long bobToken = generateAndGetId(bob);
        Token called = tokenRepository.findById(aliceToken).orElseThrow();
        called.setStatus(TokenStatus.CALLED);
        tokenRepository.saveAndFlush(called);

        view(alice, aliceToken).andExpect(jsonPath("$.status", is("CALLED")))
                .andExpect(jsonPath("$.position", is(0)))
                .andExpect(jsonPath("$.estimatedWaitMinutes", is(0)));
        view(bob, bobToken).andExpect(jsonPath("$.position", is(1)));
    }

    @Test
    void queuesOfDifferentServicesDoNotAffectEachOther() throws Exception {
        ServiceEntity other = serviceRepository.saveAndFlush(newService(5));
        generate(alice, other.getId()).andExpect(status().isCreated());
        generate(bob, other.getId()).andExpect(status().isCreated());

        generate(carol, service.getId()).andExpect(jsonPath("$.position", is(1)));
    }

    // ---------- viewing ----------

    @Test
    void myTokensListsOnlyOwnTokensNewestFirst() throws Exception {
        long first = generateAndGetId(alice);
        cancel(alice, first);
        long second = generateAndGetId(alice);
        generateAndGetId(bob);

        mockMvc.perform(get("/api/tokens/my").header(HttpHeaders.AUTHORIZATION, auth(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[?(@.id == " + second + ")].status").value("WAITING"))
                .andExpect(jsonPath("$[?(@.id == " + first + ")].status").value("CANCELLED"));
    }

    @Test
    void viewingAnotherCustomersTokenReturns403() throws Exception {
        long aliceToken = generateAndGetId(alice);

        view(bob, aliceToken).andExpect(status().isForbidden());
    }

    @Test
    void viewingUnknownTokenReturns404AndBadIdReturns400() throws Exception {
        view(alice, 999_999_999L).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", is("Token not found")));
        mockMvc.perform(get("/api/tokens/abc").header(HttpHeaders.AUTHORIZATION, auth(alice)))
                .andExpect(status().isBadRequest());
    }

    // ---------- cancellation ----------

    @Test
    void cancelOwnWaitingTokenReturns200AndRecordsHistory() throws Exception {
        long id = generateAndGetId(alice);

        cancel(alice, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("CANCELLED")))
                .andExpect(jsonPath("$.cancelledAt", notNullValue()))
                .andExpect(jsonPath("$.position", nullValue()));

        List<TokenStatusHistory> history = historyRepository.findByTokenIdOrderByChangedAtAsc(id);
        assertEquals(2, history.size());
        assertEquals(TokenStatus.CANCELLED, history.get(1).getToStatus());
    }

    @Test
    void cancellingAnotherCustomersTokenReturns403AndLeavesItWaiting() throws Exception {
        long aliceToken = generateAndGetId(alice);

        cancel(bob, aliceToken).andExpect(status().isForbidden());

        assertEquals(TokenStatus.WAITING, tokenRepository.findById(aliceToken).orElseThrow().getStatus());
    }

    @Test
    void cancellingTwiceReturns409() throws Exception {
        long id = generateAndGetId(alice);
        cancel(alice, id).andExpect(status().isOk());

        cancel(alice, id).andExpect(status().isConflict());
    }

    @Test
    void customerCannotCancelAfterBeingCalled() throws Exception {
        long id = generateAndGetId(alice);
        Token called = tokenRepository.findById(id).orElseThrow();
        called.setStatus(TokenStatus.CALLED);
        tokenRepository.saveAndFlush(called);

        cancel(alice, id).andExpect(status().isConflict());
    }

    @Test
    void cancellingUnknownTokenReturns404() throws Exception {
        cancel(alice, 999_999_999L).andExpect(status().isNotFound());
    }

    // ---------- services ----------

    @Test
    void servicesListShowsWaitingCountAndHidesInactive() throws Exception {
        ServiceEntity hidden = newService(5);
        hidden.setActive(false);
        hidden = serviceRepository.saveAndFlush(hidden);
        generateAndGetId(alice);
        long bobToken = generateAndGetId(bob);
        generateAndGetId(carol);
        cancel(bob, bobToken);

        mockMvc.perform(get("/api/services").header(HttpHeaders.AUTHORIZATION, auth(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + service.getId() + ")].waitingCount").value(2))
                .andExpect(jsonPath("$[?(@.id == " + service.getId() + ")].estimatedWaitMinutes").value(20))
                .andExpect(jsonPath("$[?(@.id == " + hidden.getId() + ")]").isEmpty())
                .andExpect(jsonPath("$[?(@.code == 'A')].name").value("Account Opening"));
    }

    @Test
    void servicesListRequiresLogin() throws Exception {
        mockMvc.perform(get("/api/services")).andExpect(status().isUnauthorized());
    }
}
