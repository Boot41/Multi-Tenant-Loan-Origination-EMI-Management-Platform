package com.loanplatform.loan_platform.domain.tenant.repository;

import com.loanplatform.loan_platform.domain.tenant.model.Tenant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface TenantRepository extends JpaRepository<Tenant, UUID> {
    boolean existsByDomain(String domain);
    Optional<Tenant> findByDomain(String domain);
}
