package com.queueless.token;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import com.queueless.dto.TokenResponse;
import com.queueless.entity.Role;
import com.queueless.entity.ServiceEntity;
import com.queueless.entity.User;
import com.queueless.exception.ConflictException;
import com.queueless.repository.ServiceRepository;
import com.queueless.repository.UserRepository;
import com.queueless.service.TokenService;

/**
 * Race-condition tests. Unlike the other tests this class is NOT
 * @Transactional: each thread must run in its own real, committed
 * transaction, otherwise there is nothing to race. It therefore cleans up its
 * own rows in @AfterEach.
 */
@SpringBootTest
class TokenConcurrencyTest {

    private static final int CUSTOMERS = 20;

    @Autowired private TokenService tokenService;
    @Autowired private UserRepository userRepository;
    @Autowired private ServiceRepository serviceRepository;
    @Autowired private JdbcTemplate jdbc;

    private ServiceEntity service;
    private final List<User> users = new ArrayList<>();

    @BeforeEach
    void setUp() {
        String u = UUID.randomUUID().toString().substring(0, 8);
        service = serviceRepository.saveAndFlush(
                new ServiceEntity("Concurrency Test " + u, u.substring(0, 4).toUpperCase(), "test", 5));
        for (int i = 0; i < CUSTOMERS; i++) {
            users.add(userRepository.saveAndFlush(
                    new User("Racer " + i, "racer-" + i + "-" + u + "@test.local", null, "hash", Role.CUSTOMER)));
        }
    }

    @AfterEach
    void cleanUp() {
        Long serviceId = service.getId();
        jdbc.update("DELETE h FROM token_status_history h JOIN tokens t ON h.token_id = t.id WHERE t.service_id = ?",
                serviceId);
        jdbc.update("DELETE FROM tokens WHERE service_id = ?", serviceId);
        jdbc.update("DELETE FROM token_sequences WHERE service_id = ?", serviceId);
        jdbc.update("DELETE FROM services WHERE id = ?", serviceId);
        users.forEach(user -> jdbc.update("DELETE FROM users WHERE id = ?", user.getId()));
    }

    /** Starts all tasks at the same instant and returns their results (value or exception). */
    private <T> List<Object> runTogether(List<Callable<T>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch startGun = new CountDownLatch(1);
        try {
            List<Future<Object>> futures = new ArrayList<>();
            for (Callable<T> task : tasks) {
                futures.add(pool.submit(() -> {
                    startGun.await();
                    try {
                        return task.call();
                    } catch (Exception ex) {
                        return ex;
                    }
                }));
            }
            startGun.countDown();
            List<Object> results = new ArrayList<>();
            for (Future<Object> future : futures) {
                results.add(future.get(60, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void twentyCustomersAtOnceGetTwentyDistinctConsecutiveNumbers() throws Exception {
        List<Callable<TokenResponse>> tasks = users.stream()
                .<Callable<TokenResponse>>map(user -> () -> tokenService.generateToken(user.getId(), service.getId()))
                .toList();

        List<Object> results = runTogether(tasks);

        List<String> numbers = results.stream()
                .peek(result -> assertTrue(result instanceof TokenResponse, "unexpected failure: " + result))
                .map(result -> ((TokenResponse) result).tokenNumber())
                .sorted()
                .toList();
        List<String> expected = IntStream.rangeClosed(1, CUSTOMERS)
                .mapToObj(i -> "%s-%03d".formatted(service.getCode(), i))
                .toList();
        assertEquals(expected, numbers);
    }

    @Test
    void sameCustomerSubmittingFiveTimesAtOnceGetsExactlyOneToken() throws Exception {
        User user = users.get(0);
        List<Callable<TokenResponse>> tasks = IntStream.range(0, 5)
                .<Callable<TokenResponse>>mapToObj(i -> () -> tokenService.generateToken(user.getId(), service.getId()))
                .toList();

        List<Object> results = runTogether(tasks);

        long succeeded = results.stream().filter(TokenResponse.class::isInstance).count();
        long conflicts = results.stream().filter(ConflictException.class::isInstance).count();
        assertEquals(1, succeeded, "results: " + results);
        assertEquals(4, conflicts, "results: " + results);
        Integer stored = jdbc.queryForObject("SELECT COUNT(*) FROM tokens WHERE user_id = ? AND service_id = ?",
                Integer.class, user.getId(), service.getId());
        assertEquals(1, stored);
    }
}
