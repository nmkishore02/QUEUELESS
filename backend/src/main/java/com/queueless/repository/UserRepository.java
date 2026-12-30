package com.queueless.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.queueless.entity.Role;
import com.queueless.entity.User;

/**
 * Spring Data generates the implementation at runtime. Method names are
 * parsed into queries: findByEmail becomes "... WHERE email = ?".
 */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByRole(Role role);
}
