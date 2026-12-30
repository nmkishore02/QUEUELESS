package com.queueless.dto;

import com.queueless.entity.ServiceEntity;

public record AdminServiceResponse(Long id, String name, String code, String description, int avgServiceMinutes,
                                   boolean active) {

    public static AdminServiceResponse from(ServiceEntity service) {
        return new AdminServiceResponse(service.getId(), service.getName(), service.getCode(),
                service.getDescription(), service.getAvgServiceMinutes(), service.isActive());
    }
}
