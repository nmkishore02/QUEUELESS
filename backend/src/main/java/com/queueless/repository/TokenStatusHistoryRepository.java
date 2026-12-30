package com.queueless.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.queueless.entity.TokenStatusHistory;

public interface TokenStatusHistoryRepository extends JpaRepository<TokenStatusHistory, Long> {

    List<TokenStatusHistory> findByTokenIdOrderByChangedAtAsc(Long tokenId);
}
