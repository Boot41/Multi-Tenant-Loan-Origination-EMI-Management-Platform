package com.loanplatform.loan_platform.domain.tenant.service;

import com.loanplatform.loan_platform.adapter.outbound.mambu.dto.MambuBranchResponse;
import com.loanplatform.loan_platform.domain.tenant.model.LoanProductConfigSnapshot;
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
import com.loanplatform.loan_platform.port.outbound.MambuPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TenantService implements TenantUseCase {

    private final TenantRepository tenantRepository;
    private final MambuPort mambuPort;
    private final TenantMapper tenantMapper;

    @Override
    @TenantAware
    @Transactional(noRollbackFor = MambuIntegrationException.class)
    public TenantResponse registerTenant(TenantRegistrationRequest request) {
        if (tenantRepository.existsByDomain(request.getDomain())) {
            throw new TenantConflictException("Tenant domain already exists: " + request.getDomain());
        }
        validateLoanConfigRange(request.getLoanProductConfig());

        Tenant tenant = Tenant.builder()
                .id(UUID.randomUUID())
                .name(request.getName())
                .domain(request.getDomain())
                .planTier(request.getPlanTier())
                .loanProductConfig(LoanProductConfigSnapshot.fromRequest(request.getLoanProductConfig()))
                .status(TenantStatus.PENDING)
                .build();

        try {
            tenant = tenantRepository.save(tenant);
        } catch (DataIntegrityViolationException ex) {
            throw new TenantConflictException("Tenant domain already exists: " + request.getDomain());
        }

        MambuBranchResponse branchResponse = null;
        try {
            branchResponse = mambuPort.createBranch(
                    tenant.getId().toString(),
                    request.getName(),
                    request.getAdminEmail(),
                    request.getAdminPhone()
            );
            tenant.setMambuBranchId(branchResponse.getId());
            tenantRepository.save(tenant);

            var productResponse = mambuPort.createLoanProduct(
                    branchResponse.getEncodedKey(),
                    request.getLoanProductConfig()
            );

            tenant.setMambuBranchId(branchResponse.getId());
            tenant.setMambuLoanProductId(productResponse.getId());
            tenant.setStatus(TenantStatus.ACTIVE);
            Tenant updated = tenantRepository.save(tenant);

            TenantResponse response = tenantMapper.toTenantResponse(updated);
            response.setUpdatedAt(null);
            return response;
        } catch (Exception ex) {
            tenant.setStatus(TenantStatus.FAILED);
            if (branchResponse != null) {
                tenant.setMambuBranchId(branchResponse.getId());
            }
            tenantRepository.save(tenant);
            log.error("Tenant onboarding failed for domain={}", request.getDomain(), ex);
            throw new MambuIntegrationException(
                    "Tenant onboarding failed while provisioning in Mambu. tenantId=" + tenant.getId(),
                    ex
            );
        }
    }

    @Override
    @TenantAware
    @Transactional(readOnly = true)
    public TenantResponse getTenant(UUID tenantId) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new TenantNotFoundException("Tenant not found: " + tenantId));

        return tenantMapper.toTenantResponse(tenant);
    }

    @Override
    @TenantAware
    @Transactional(readOnly = true)
    public List<TenantResponse> listTenants() {
        return tenantRepository.findAll().stream()
                .map(tenantMapper::toTenantResponse)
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

    private void validateLoanConfigRange(LoanProductConfigRequest config) {
        if (config.getMinLoanAmount().compareTo(config.getMaxLoanAmount()) > 0) {
            throw new IllegalArgumentException("minLoanAmount cannot be greater than maxLoanAmount");
        }
        if (config.getMinTenureMonths() > config.getMaxTenureMonths()) {
            throw new IllegalArgumentException("minTenureMonths cannot be greater than maxTenureMonths");
        }
    }
}
