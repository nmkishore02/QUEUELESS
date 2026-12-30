package com.queueless.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.queueless.entity.TokenStatusHistory;

public interface TokenStatusHistoryRepository extends JpaRepository<TokenStatusHistory, Long> {

    List<TokenStatusHistory> findByTokenIdOrderByChangedAtAsc(Long tokenId);

    /** With the user who made each change loaded; id breaks ties between equal timestamps. */
    @EntityGraph(attributePaths = "changedBy")
    List<TokenStatusHistory> findByTokenIdOrderByChangedAtAscIdAsc(Long tokenId);
}
