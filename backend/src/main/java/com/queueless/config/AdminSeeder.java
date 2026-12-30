package com.queueless.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.queueless.entity.Role;
import com.queueless.entity.User;
import com.queueless.repository.UserRepository;

/**
 * Creates the first admin account at startup if none exists.
 *
 * It cannot be a Flyway SQL script because the password must be hashed with
 * BCrypt and must come from configuration, not from a file in git.
 * An ApplicationRunner runs once, after the application context is ready.
 */
@Component
public class AdminSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminName;
    private final String adminEmail;
    private final String adminPassword;

    public AdminSeeder(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       @Value("${queueless.admin.name}") String adminName,
                       @Value("${queueless.admin.email}") String adminEmail,
                       @Value("${queueless.admin.password}") String adminPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminName = adminName;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsByRole(Role.ADMIN)) {
            return;
        }
        if (adminEmail.isBlank() || adminPassword.isBlank()) {
            log.warn("No admin account exists and ADMIN_EMAIL / ADMIN_PASSWORD are not set: admin not created");
            return;
        }
        userRepository.save(new User(adminName, adminEmail.trim().toLowerCase(), null,
                passwordEncoder.encode(adminPassword), Role.ADMIN));
        log.info("Created initial admin account {}", adminEmail);
    }
}
