package com.queueless.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.queueless.entity.ServiceEntity;

public interface ServiceRepository extends JpaRepository<ServiceEntity, Long> {

    List<ServiceEntity> findByActiveTrueOrderByNameAsc();

    List<ServiceEntity> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByCodeIgnoreCase(String code);

    // "AndIdNot": used when editing, to ignore the service being edited itself.
    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);
}
