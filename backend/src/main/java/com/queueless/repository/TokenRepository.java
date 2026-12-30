package com.queueless.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.queueless.entity.Token;
import com.queueless.entity.TokenStatus;

import jakarta.persistence.LockModeType;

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

    // ---------- locking reads ----------
    // PESSIMISTIC_WRITE adds "FOR UPDATE" to the SELECT: the row stays locked
    // until the transaction ends, so two requests cannot change the same
    // token at the same time (one waits for the other).

    /** The next customer in line: lowest waiting number of that day's queue, locked. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Token> findFirstByServiceIdAndQueueDateAndStatusOrderBySequenceNoAsc(Long serviceId, LocalDate queueDate,
            TokenStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Token t where t.id = :id")
    Optional<Token> findByIdForUpdate(@Param("id") Long id);

    // ---------- admin views ----------

    /** Tokens of one day with customer and service loaded, optionally for one service. */
    @Query("""
            select t from Token t
            join fetch t.user
            join fetch t.service s
            where t.queueDate = :queueDate
              and t.status in :statuses
              and (:serviceId is null or s.id = :serviceId)
            order by s.name, t.sequenceNo
            """)
    List<Token> findForAdmin(@Param("queueDate") LocalDate queueDate,
            @Param("statuses") Collection<TokenStatus> statuses, @Param("serviceId") Long serviceId);

    @Query("select t from Token t join fetch t.service where t.queueDate = :queueDate")
    List<Token> findAllForDay(@Param("queueDate") LocalDate queueDate);
}
