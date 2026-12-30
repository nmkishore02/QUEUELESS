package com.queueless.repository;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import com.queueless.entity.ServiceEntity;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ServiceRepositoryTest {

    @Autowired
    private ServiceRepository serviceRepository;

    @Test
    void seedMigrationInsertedServices() {
        List<String> codes = serviceRepository.findAll().stream().map(ServiceEntity::getCode).toList();

        assertTrue(codes.containsAll(List.of("A", "B", "C", "D")), "seeded codes missing, found " + codes);
    }

    @Test
    void activeListExcludesInactiveServices() {
        ServiceEntity active = serviceRepository.saveAndFlush(RepositoryTestSupport.service());
        ServiceEntity inactive = RepositoryTestSupport.service();
        inactive.setActive(false);
        inactive = serviceRepository.saveAndFlush(inactive);

        List<Long> ids = serviceRepository.findByActiveTrueOrderByNameAsc().stream().map(ServiceEntity::getId).toList();

        assertTrue(ids.contains(active.getId()));
        assertFalse(ids.contains(inactive.getId()));
    }
}
