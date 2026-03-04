package com.loanplatform.loan_platform.domain.loan.repository;

import com.loanplatform.loan_platform.domain.loan.model.LoanInstallment;
import com.loanplatform.loan_platform.domain.loan.model.LoanInstallmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface LoanInstallmentRepository extends JpaRepository<LoanInstallment, UUID> {

    List<LoanInstallment> findByTenantIdAndApplicationIdOrderByInstallmentNumberAsc(UUID tenantId, UUID applicationId);

    List<LoanInstallment> findByTenantIdAndBorrowerIdAndApplicationIdOrderByInstallmentNumberAsc(
            UUID tenantId,
            UUID borrowerId,
            UUID applicationId
    );

    void deleteByTenantIdAndApplicationId(UUID tenantId, UUID applicationId);

    long countByTenantIdAndApplicationId(UUID tenantId, UUID applicationId);

    List<LoanInstallment> findByTenantIdAndDueDateLessThanEqualAndStatus(
            UUID tenantId,
            LocalDate dueDate,
            LoanInstallmentStatus status
    );
}
