package com.queueless.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.queueless.entity.Token;
import com.queueless.entity.TokenStatus;

public interface TokenRepository extends JpaRepository<Token, Long> {

    // @EntityGraph loads each token's service in the same query (a JOIN),
    // instead of one extra query per token (the "N+1 select" problem).
    @EntityGraph(attributePaths = "service")
    List<Token> findByUserIdOrderByCreatedAtDesc(Long userId);

    boolean existsByUserIdAndServiceIdAndStatusIn(Long userId, Long serviceId, Collection<TokenStatus> statuses);

    /** How many tokens with the given status are ahead of sequenceNo in one day's queue. */
    long countByServiceIdAndQueueDateAndStatusAndSequenceNoLessThan(Long serviceId, LocalDate queueDate,
            TokenStatus status, int sequenceNo);

    /** Active tokens left over from earlier days. */
    List<Token> findByUserIdAndStatusInAndQueueDateBefore(Long userId, Collection<TokenStatus> statuses,
            LocalDate queueDate);

    /** One row per service: [serviceId, count] of tokens with the given status on the given day. */
    @Query("""
            select t.service.id, count(t)
            from Token t
            where t.queueDate = :queueDate and t.status = :status
            group by t.service.id
            """)
    List<Object[]> countByServiceForDay(@Param("queueDate") LocalDate queueDate, @Param("status") TokenStatus status);
}
