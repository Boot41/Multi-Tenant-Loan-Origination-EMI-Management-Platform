package com.loanplatform.loan_platform.adapter.inbound.rest;

import com.loanplatform.loan_platform.dto.request.ActivateTenantRequest;
import com.loanplatform.loan_platform.dto.request.SuspendTenantRequest;
import com.loanplatform.loan_platform.dto.request.TenantRegistrationRequest;
import com.loanplatform.loan_platform.dto.response.TenantActivationResponse;
import com.loanplatform.loan_platform.dto.response.TenantResponse;
import com.loanplatform.loan_platform.dto.response.TenantSuspensionResponse;
import com.loanplatform.loan_platform.port.inbound.TenantUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tenants")
@RequiredArgsConstructor
@Validated
@Tag(name = "Tenant Onboarding", description = "Flow 1 tenant onboarding APIs")
@SecurityRequirement(name = "basicAuth")
public class TenantController {

    private final TenantUseCase tenantUseCase;

    @PostMapping
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    @Operation(summary = "Register tenant", description = "Registers tenant and provisions Mambu branch and loan product")
    @ApiResponse(responseCode = "201", description = "Tenant onboarded")
    public ResponseEntity<TenantResponse> registerTenant(@Valid @RequestBody TenantRegistrationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(tenantUseCase.registerTenant(request));
    }

    @GetMapping("/{tenantId}")
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    @Operation(summary = "Get tenant by ID")
    @ApiResponse(responseCode = "200", description = "Tenant fetched")
    public ResponseEntity<TenantResponse> getTenant(@PathVariable UUID tenantId) {
        return ResponseEntity.ok(tenantUseCase.getTenant(tenantId));
    }

    @PutMapping("/{tenantId}/activate")
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    @Operation(summary = "Activate tenant")
    @ApiResponse(responseCode = "200", description = "Tenant activated")
    public ResponseEntity<TenantActivationResponse> activateTenant(@PathVariable UUID tenantId) {
        return ResponseEntity.ok(tenantUseCase.activateTenant(tenantId, new ActivateTenantRequest()));
    }

    @PutMapping("/{tenantId}/suspend")
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    @Operation(summary = "Suspend tenant")
    @ApiResponse(responseCode = "200", description = "Tenant suspended")
    public ResponseEntity<TenantSuspensionResponse> suspendTenant(
            @PathVariable UUID tenantId,
            @Valid @RequestBody SuspendTenantRequest request
    ) {
        return ResponseEntity.ok(tenantUseCase.suspendTenant(tenantId, request));
    }
}
