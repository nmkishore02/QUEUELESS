package com.queueless.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;

import com.queueless.entity.Role;
import com.queueless.entity.User;

/**
 * @DataJpaTest loads only the persistence layer (entities, repositories,
 * Flyway) and wraps every test in a transaction that is ROLLED BACK at the
 * end, so the tests leave no rows behind.
 *
 * replace = NONE means "use the real MySQL database", not an in-memory one:
 * the constraints under test (unique keys, generated column) are MySQL features.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    void savesUserAndFindsByEmail() {
        User saved = userRepository.saveAndFlush(RepositoryTestSupport.customer());

        assertNotNull(saved.getId());
        assertNotNull(saved.getCreatedAt());

        User found = userRepository.findByEmail(saved.getEmail()).orElseThrow();
        assertEquals(saved.getId(), found.getId());
        assertEquals(Role.CUSTOMER, found.getRole());
        assertTrue(userRepository.existsByEmail(saved.getEmail()));
        assertFalse(userRepository.existsByEmail("nobody-" + RepositoryTestSupport.unique() + "@test.local"));
    }

    @Test
    void rejectsDuplicateEmail() {
        User first = userRepository.saveAndFlush(RepositoryTestSupport.customer());
        User duplicate = new User("Someone Else", first.getEmail(), null, "hash", Role.CUSTOMER);

        assertThrows(DataIntegrityViolationException.class, () -> userRepository.saveAndFlush(duplicate));
    }
}
