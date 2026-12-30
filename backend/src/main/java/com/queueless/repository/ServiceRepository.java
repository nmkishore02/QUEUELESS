package com.queueless.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.queueless.entity.ServiceEntity;

public interface ServiceRepository extends JpaRepository<ServiceEntity, Long> {

    List<ServiceEntity> findByActiveTrueOrderByNameAsc();
}
