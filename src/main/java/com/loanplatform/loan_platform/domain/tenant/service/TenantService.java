package com.loanplatform.loan_platform.domain.tenant.service;

import com.loanplatform.loan_platform.adapter.outbound.mambu.MambuAdapter;
import com.loanplatform.loan_platform.domain.tenant.model.Tenant;
import com.loanplatform.loan_platform.domain.tenant.model.TenantStatus;
import com.loanplatform.loan_platform.domain.tenant.repository.TenantRepository;
import com.loanplatform.loan_platform.dto.request.ActivateTenantRequest;
import com.loanplatform.loan_platform.dto.request.LoanProductConfigRequest;
import com.loanplatform.loan_platform.dto.request.SuspendTenantRequest;
import com.loanplatform.loan_platform.dto.request.TenantRegistrationRequest;
import com.loanplatform.loan_platform.dto.response.TenantActivationResponse;
import com.loanplatform.loan_platform.dto.response.TenantResponse;
import com.loanplatform.loan_platform.dto.response.TenantSuspensionResponse;
import com.loanplatform.loan_platform.exception.MambuIntegrationException;
import com.loanplatform.loan_platform.exception.TenantConflictException;
import com.loanplatform.loan_platform.exception.TenantNotFoundException;
import com.loanplatform.loan_platform.mapper.TenantMapper;
import com.loanplatform.loan_platform.multitenancy.TenantAware;
import com.loanplatform.loan_platform.port.inbound.TenantUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
@Slf4j
public class TenantService implements TenantUseCase {

    private final TenantRepository tenantRepository;
    private final MambuAdapter mambuAdapter;
    private final TenantMapper tenantMapper;

    private final Map<UUID, LoanProductConfigRequest> loanProductConfigs = new ConcurrentHashMap<>();

    @Override
    @TenantAware
    @Transactional
    public TenantResponse registerTenant(TenantRegistrationRequest request) {
        if (tenantRepository.existsByDomain(request.getDomain())) {
            throw new TenantConflictException("Tenant domain already exists: " + request.getDomain());
        }

        Tenant tenant = Tenant.builder()
                .id(UUID.randomUUID())
                .name(request.getName())
                .domain(request.getDomain())
                .planTier(request.getPlanTier())
                .status(TenantStatus.PENDING)
                .build();

        tenantRepository.save(tenant);

        try {
            var branchResponse = mambuAdapter.createBranch(
                    tenant.getId().toString(),
                    request.getName()
            );

            var productResponse = mambuAdapter.createLoanProduct(
                    branchResponse.getEncodedKey(),
                    request.getLoanProductConfig()
            );

            tenant.setMambuBranchId(branchResponse.getId());
            tenant.setMambuLoanProductId(productResponse.getId());
            tenant.setStatus(TenantStatus.ACTIVE);
            Tenant updated = tenantRepository.save(tenant);

            loanProductConfigs.put(updated.getId(), request.getLoanProductConfig());

            TenantResponse response = tenantMapper.toTenantResponse(updated, null);
            response.setUpdatedAt(null);
            return response;
        } catch (Exception ex) {
            log.error("Tenant onboarding failed for domain={}", request.getDomain(), ex);
            throw new MambuIntegrationException("Tenant onboarding failed while provisioning in Mambu", ex);
        }
    }

    @Override
    @TenantAware
    @Transactional(readOnly = true)
    public TenantResponse getTenant(UUID tenantId) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new TenantNotFoundException("Tenant not found: " + tenantId));

        return tenantMapper.toTenantResponse(tenant, loanProductConfigs.get(tenant.getId()));
    }

    @Override
    @TenantAware
    @Transactional(readOnly = true)
    public List<TenantResponse> listTenants() {
        return tenantRepository.findAll().stream()
                .map(tenant -> tenantMapper.toTenantResponse(tenant, loanProductConfigs.get(tenant.getId())))
                .toList();
    }

    @Override
    @TenantAware
    @Transactional
    public TenantActivationResponse activateTenant(UUID tenantId, ActivateTenantRequest request) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new TenantNotFoundException("Tenant not found: " + tenantId));

        tenant.setStatus(TenantStatus.ACTIVE);
        tenantRepository.save(tenant);

        return TenantActivationResponse.builder()
                .tenantId(tenant.getId())
                .status(tenant.getStatus().name())
                .activatedAt(Instant.now())
                .build();
    }

    @Override
    @TenantAware
    @Transactional
    public TenantSuspensionResponse suspendTenant(UUID tenantId, SuspendTenantRequest request) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new TenantNotFoundException("Tenant not found: " + tenantId));

        tenant.setStatus(TenantStatus.SUSPENDED);
        tenantRepository.save(tenant);

        return TenantSuspensionResponse.builder()
                .tenantId(tenant.getId())
                .status(tenant.getStatus().name())
                .reason(request.getReason())
                .suspendedAt(Instant.now())
                .build();
    }
}
