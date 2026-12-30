package com.queueless;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Starts the whole application context against the real MySQL database.
 * Fails if any bean cannot be created, a migration fails, or an entity does
 * not match its table (spring.jpa.hibernate.ddl-auto=validate).
 */
@SpringBootTest
class QueuelessBackendApplicationTests {

    @Test
    void contextLoads() {
    }
}
