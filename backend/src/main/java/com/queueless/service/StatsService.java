package com.queueless.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.Predicate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.queueless.dto.StatsResponse;
import com.queueless.dto.StatsResponse.ServiceStats;
import com.queueless.entity.ServiceEntity;
import com.queueless.entity.Token;
import com.queueless.entity.TokenStatus;
import com.queueless.repository.ServiceRepository;
import com.queueless.repository.TokenRepository;

@Service
public class StatsService {

    private final TokenRepository tokenRepository;
    private final ServiceRepository serviceRepository;
    private final Clock clock;

    public StatsService(TokenRepository tokenRepository, ServiceRepository serviceRepository, Clock clock) {
        this.tokenRepository = tokenRepository;
        this.serviceRepository = serviceRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public StatsResponse getStats(LocalDate date) {
        LocalDate day = date != null ? date : LocalDate.now(clock);
        List<Token> tokens = tokenRepository.findAllForDay(day);

        // Every service gets a row, including those with no tokens today.
        List<ServiceStats> perService = serviceRepository.findAllByOrderByNameAsc().stream()
                .map(service -> statsFor(service, tokens))
                .toList();

        // Wait: created -> called, for every token that reached the counter.
        OptionalDouble averageWait = tokens.stream()
                .filter(token -> token.getCalledAt() != null)
                .mapToDouble(token -> minutesBetween(token.getCreatedAt(), token.getCalledAt()))
                .average();
        // Service time: called -> completed.
        OptionalDouble averageService = tokens.stream()
                .filter(token -> token.getStatus() == TokenStatus.COMPLETED
                        && token.getCalledAt() != null && token.getCompletedAt() != null)
                .mapToDouble(token -> minutesBetween(token.getCalledAt(), token.getCompletedAt()))
                .average();

        return new StatsResponse(day, tokens.size(),
                count(tokens, has(TokenStatus.WAITING)), count(tokens, has(TokenStatus.CALLED)),
                count(tokens, has(TokenStatus.COMPLETED)), count(tokens, has(TokenStatus.CANCELLED)),
                count(tokens, has(TokenStatus.NO_SHOW)), round(averageWait), round(averageService), perService);
    }

    private ServiceStats statsFor(ServiceEntity service, List<Token> allTokens) {
        List<Token> own = allTokens.stream()
                .filter(token -> token.getService().getId().equals(service.getId()))
                .toList();
        return new ServiceStats(service.getId(), service.getName(), own.size(),
                count(own, has(TokenStatus.WAITING)), count(own, has(TokenStatus.CALLED)),
                count(own, has(TokenStatus.COMPLETED)), count(own, has(TokenStatus.CANCELLED)),
                count(own, has(TokenStatus.NO_SHOW)));
    }

    private static Predicate<Token> has(TokenStatus status) {
        return token -> token.getStatus() == status;
    }

    private static long count(List<Token> tokens, Predicate<Token> condition) {
        return tokens.stream().filter(condition).count();
    }

    private static double minutesBetween(java.time.Instant from, java.time.Instant to) {
        return Duration.between(from, to).toMillis() / 60_000.0;
    }

    /** One decimal place, or null when there was nothing to average. */
    private static Double round(OptionalDouble value) {
        return value.isPresent() ? Math.round(value.getAsDouble() * 10.0) / 10.0 : null;
    }
}
