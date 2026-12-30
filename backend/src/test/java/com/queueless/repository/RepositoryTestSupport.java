package com.queueless.repository;

import java.util.UUID;

import com.queueless.entity.Role;
import com.queueless.entity.ServiceEntity;
import com.queueless.entity.User;

/** Builders for test data with unique values, so tests never collide with existing rows. */
final class RepositoryTestSupport {

    private RepositoryTestSupport() {
    }

    static String unique() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    static User customer() {
        return new User("Test Customer", "cust-" + unique() + "@test.local", "9999999999",
                "not-a-real-hash", Role.CUSTOMER);
    }

    static ServiceEntity service() {
        String u = unique();
        return new ServiceEntity("Test Service " + u, u.substring(0, 5), "created by a test", 10);
    }
}
