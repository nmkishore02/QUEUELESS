package com.queueless.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.queueless.entity.TokenSequence;
import com.queueless.entity.TokenSequenceId;

public interface TokenSequenceRepository extends JpaRepository<TokenSequence, TokenSequenceId> {
}
