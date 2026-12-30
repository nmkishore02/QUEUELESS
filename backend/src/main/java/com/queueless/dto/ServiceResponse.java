package com.queueless.dto;

import com.queueless.entity.ServiceEntity;

/**
 * A service as shown to customers. waitingCount is today's WAITING tokens;
 * estimatedWaitMinutes is what a customer joining now could expect.
 */
public record ServiceResponse(Long id, String name, String code, String description, int avgServiceMinutes,
                              long waitingCount, long estimatedWaitMinutes) {

    public static ServiceResponse from(ServiceEntity service, long waitingCount) {
        return new ServiceResponse(service.getId(), service.getName(), service.getCode(), service.getDescription(),
                service.getAvgServiceMinutes(), waitingCount, waitingCount * service.getAvgServiceMinutes());
    }
}
