package com.queueless.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.queueless.dto.ServiceResponse;
import com.queueless.entity.TokenStatus;
import com.queueless.repository.ServiceRepository;
import com.queueless.repository.TokenRepository;

@Service
public class ServiceCatalogService {

    private final ServiceRepository serviceRepository;
    private final TokenRepository tokenRepository;
    private final Clock clock;

    public ServiceCatalogService(ServiceRepository serviceRepository, TokenRepository tokenRepository, Clock clock) {
        this.serviceRepository = serviceRepository;
        this.tokenRepository = tokenRepository;
        this.clock = clock;
    }

    /** Active services, each with how many customers are waiting today. */
    @Transactional(readOnly = true)
    public List<ServiceResponse> listActiveServices() {
        // One grouped query for all services, rather than one count per service.
        Map<Long, Long> waitingByService = new HashMap<>();
        for (Object[] row : tokenRepository.countByServiceForDay(LocalDate.now(clock), TokenStatus.WAITING)) {
            waitingByService.put((Long) row[0], (Long) row[1]);
        }
        return serviceRepository.findByActiveTrueOrderByNameAsc().stream()
                .map(service -> ServiceResponse.from(service, waitingByService.getOrDefault(service.getId(), 0L)))
                .toList();
    }
}
