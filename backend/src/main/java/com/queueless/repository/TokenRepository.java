package com.queueless.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.queueless.entity.Token;
import com.queueless.entity.TokenStatus;

public interface TokenRepository extends JpaRepository<Token, Long> {

    List<Token> findByUserIdOrderByCreatedAtDesc(Long userId);

    boolean existsByUserIdAndServiceIdAndStatusIn(Long userId, Long serviceId, Collection<TokenStatus> statuses);
}
