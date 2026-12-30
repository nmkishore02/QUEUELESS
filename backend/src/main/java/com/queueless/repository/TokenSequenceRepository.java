package com.queueless.repository;

import java.time.LocalDate;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.queueless.entity.TokenSequence;
import com.queueless.entity.TokenSequenceId;

public interface TokenSequenceRepository extends JpaRepository<TokenSequence, TokenSequenceId> {

    /**
     * Atomically advances today's counter for a service, creating it at 1 if
     * this is the first token of the day.
     *
     * It is ONE statement, so MySQL takes an exclusive row lock and holds it
     * until the surrounding transaction ends. A second request for the same
     * service waits here, then sees the already-incremented value. That is
     * what makes duplicate token numbers impossible.
     */
    @Modifying
    @Query(value = """
            INSERT INTO token_sequences (service_id, queue_date, last_sequence)
            VALUES (:serviceId, :queueDate, 1)
            ON DUPLICATE KEY UPDATE last_sequence = last_sequence + 1
            """, nativeQuery = true)
    void increment(@Param("serviceId") Long serviceId, @Param("queueDate") LocalDate queueDate);

    /** Read in the same transaction as increment(): returns the number this request owns. */
    @Query(value = "SELECT last_sequence FROM token_sequences WHERE service_id = :serviceId AND queue_date = :queueDate",
            nativeQuery = true)
    int currentValue(@Param("serviceId") Long serviceId, @Param("queueDate") LocalDate queueDate);
}
