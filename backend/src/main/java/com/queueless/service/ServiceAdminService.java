package com.queueless.service;

import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.queueless.dto.AdminServiceResponse;
import com.queueless.dto.ServiceRequest;
import com.queueless.entity.ServiceEntity;
import com.queueless.exception.ConflictException;
import com.queueless.exception.ResourceNotFoundException;
import com.queueless.repository.ServiceRepository;

/** Creating and editing the services customers can queue for. */
@Service
public class ServiceAdminService {

    private final ServiceRepository serviceRepository;

    public ServiceAdminService(ServiceRepository serviceRepository) {
        this.serviceRepository = serviceRepository;
    }

    @Transactional(readOnly = true)
    public List<AdminServiceResponse> listAll() {
        return serviceRepository.findAllByOrderByNameAsc().stream().map(AdminServiceResponse::from).toList();
    }

    @Transactional
    public AdminServiceResponse create(ServiceRequest request) {
        String name = request.name().trim();
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (serviceRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("A service with this name already exists");
        }
        if (serviceRepository.existsByCodeIgnoreCase(code)) {
            throw new ConflictException("A service with this code already exists");
        }
        ServiceEntity service = new ServiceEntity(name, code, clean(request.description()),
                request.avgServiceMinutes());
        if (request.active() != null) {
            service.setActive(request.active());
        }
        return AdminServiceResponse.from(serviceRepository.save(service));
    }

    /**
     * Deactivating a service hides it from customers and stops new tokens;
     * tokens already in its queue can still be called and completed.
     */
    @Transactional
    public AdminServiceResponse update(Long id, ServiceRequest request) {
        ServiceEntity service = serviceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Service not found"));
        String name = request.name().trim();
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (serviceRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("A service with this name already exists");
        }
        if (serviceRepository.existsByCodeIgnoreCaseAndIdNot(code, id)) {
            throw new ConflictException("A service with this code already exists");
        }
        service.setName(name);
        service.setCode(code);
        service.setDescription(clean(request.description()));
        service.setAvgServiceMinutes(request.avgServiceMinutes());
        if (request.active() != null) {
            service.setActive(request.active());
        }
        return AdminServiceResponse.from(service);
    }

    private String clean(String text) {
        return (text == null || text.isBlank()) ? null : text.trim();
    }
}
