package com.loanplatform.loan_platform.adapter.outbound.notification;

import com.loanplatform.loan_platform.port.outbound.BorrowerNotificationPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Slf4j
public class BorrowerNotificationAdapter implements BorrowerNotificationPort {

    @Override
    public void onKycSubmitted(UUID borrowerId, UUID tenantId, int documentCount) {
        log.info("KYC submitted borrowerId={} tenantId={} documentCount={}", borrowerId, tenantId, documentCount);
    }

    @Override
    public void onKycVerified(UUID borrowerId, UUID tenantId) {
        log.info("KYC verified borrowerId={} tenantId={}", borrowerId, tenantId);
    }

    @Override
    public void onKycRejected(UUID borrowerId, UUID tenantId, String reason) {
        log.info("KYC rejected borrowerId={} tenantId={} reason={}", borrowerId, tenantId, reason);
    }

    @Override
    public void onLoanApproved(UUID borrowerId, UUID tenantId, UUID applicationId) {
        log.info("Loan approved borrowerId={} tenantId={} applicationId={}", borrowerId, tenantId, applicationId);
    }

    @Override
    public void onLoanRejected(UUID borrowerId, UUID tenantId, UUID applicationId, String reason) {
        log.info("Loan rejected borrowerId={} tenantId={} applicationId={} reason={}",
                borrowerId, tenantId, applicationId, reason);
    }

    @Override
    public void onLoanDisbursed(UUID borrowerId, UUID tenantId, UUID applicationId, String summaryMessage) {
        log.info("Loan disbursed borrowerId={} tenantId={} applicationId={} summary={}",
                borrowerId, tenantId, applicationId, summaryMessage);
    }
}
