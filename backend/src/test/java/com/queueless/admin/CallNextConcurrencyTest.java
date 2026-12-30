package com.queueless.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import com.queueless.dto.AdminTokenResponse;
import com.queueless.entity.Role;
import com.queueless.entity.ServiceEntity;
import com.queueless.entity.User;
import com.queueless.exception.ResourceNotFoundException;
import com.queueless.repository.ServiceRepository;
import com.queueless.repository.UserRepository;
import com.queueless.service.AdminQueueService;
import com.queueless.service.TokenService;

/**
 * Several counters press "call next" at the same instant. Not @Transactional
 * (each thread needs its own committed transaction), so it cleans up after itself.
 */
@SpringBootTest
class CallNextConcurrencyTest {

    private static final int WAITING = 6;
    private static final int COUNTERS = 10;

    @Autowired private AdminQueueService adminQueueService;
    @Autowired private TokenService tokenService;
    @Autowired private UserRepository userRepository;
    @Autowired private ServiceRepository serviceRepository;
    @Autowired private JdbcTemplate jdbc;

    private ServiceEntity service;
    private User admin;
    private final List<User> users = new ArrayList<>();

    @BeforeEach
    void setUp() {
        String u = UUID.randomUUID().toString().substring(0, 8);
        service = serviceRepository.saveAndFlush(new ServiceEntity("Call Next Test " + u, "T" + u.substring(0, 4), "test", 5));
        admin = userRepository.saveAndFlush(new User("Race Admin", "race-admin-" + u + "@test.local", null, "hash", Role.ADMIN));
        users.add(admin);
        for (int i = 0; i < WAITING; i++) {
            User customer = userRepository.saveAndFlush(
                    new User("Waiter " + i, "waiter-" + i + "-" + u + "@test.local", null, "hash", Role.CUSTOMER));
            users.add(customer);
            tokenService.generateToken(customer.getId(), service.getId());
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

    @Test
    void tenCountersCallingAtOnceNeverGetTheSameCustomer() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(COUNTERS);
        CountDownLatch startGun = new CountDownLatch(1);
        List<Future<Object>> futures = new ArrayList<>();
        for (int i = 0; i < COUNTERS; i++) {
            futures.add(pool.submit(() -> {
                startGun.await();
                try {
                    return adminQueueService.callNext(admin.getId(), service.getId());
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
        pool.shutdownNow();

        List<String> called = results.stream().filter(AdminTokenResponse.class::isInstance)
                .map(result -> ((AdminTokenResponse) result).tokenNumber()).sorted().toList();
        long emptyQueue = results.stream().filter(ResourceNotFoundException.class::isInstance).count();

        // 6 customers, 10 attempts: exactly 6 succeed, each with a different
        // customer, and the other 4 are told the queue is empty.
        assertEquals(WAITING, called.size(), "results: " + results);
        assertEquals(WAITING, called.stream().distinct().count(), "a customer was called twice: " + called);
        assertEquals(COUNTERS - WAITING, emptyQueue, "results: " + results);
        assertTrue(called.get(0).endsWith("-001") && called.get(WAITING - 1).endsWith("-006"), called.toString());
        Integer stillWaiting = jdbc.queryForObject(
                "SELECT COUNT(*) FROM tokens WHERE service_id = ? AND status = 'WAITING'", Integer.class, service.getId());
        assertEquals(0, stillWaiting);
    }
}
