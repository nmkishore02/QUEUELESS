package com.queueless.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.queueless.dto.AdminServiceResponse;
import com.queueless.dto.ServiceRequest;
import com.queueless.service.ServiceAdminService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/services")
public class AdminServiceController {

    private final ServiceAdminService serviceAdminService;

    public AdminServiceController(ServiceAdminService serviceAdminService) {
        this.serviceAdminService = serviceAdminService;
    }

    /** All services, including inactive ones (customers only see active ones). */
    @GetMapping
    public List<AdminServiceResponse> listAll() {
        return serviceAdminService.listAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminServiceResponse create(@Valid @RequestBody ServiceRequest request) {
        return serviceAdminService.create(request);
    }

    // PUT = replace the whole resource: the body carries every editable field.
    @PutMapping("/{id}")
    public AdminServiceResponse update(@PathVariable Long id, @Valid @RequestBody ServiceRequest request) {
        return serviceAdminService.update(id, request);
    }
}
