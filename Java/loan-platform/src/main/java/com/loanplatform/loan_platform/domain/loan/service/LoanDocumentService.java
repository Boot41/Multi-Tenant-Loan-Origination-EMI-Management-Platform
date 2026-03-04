package com.loanplatform.loan_platform.domain.loan.service;

import com.loanplatform.loan_platform.domain.loan.model.LoanApplication;
import com.loanplatform.loan_platform.domain.loan.model.LoanApplicationStatus;
import com.loanplatform.loan_platform.domain.loan.model.LoanDocument;
import com.loanplatform.loan_platform.domain.loan.model.LoanDocumentStatus;
import com.loanplatform.loan_platform.domain.loan.model.LoanLifecycleEvent;
import com.loanplatform.loan_platform.domain.loan.model.LoanLifecycleState;
import com.loanplatform.loan_platform.domain.loan.model.LoanStateHistory;
import com.loanplatform.loan_platform.domain.loan.repository.LoanApplicationRepository;
import com.loanplatform.loan_platform.domain.loan.repository.LoanDocumentRepository;
import com.loanplatform.loan_platform.domain.loan.repository.LoanStateHistoryRepository;
import com.loanplatform.loan_platform.dto.request.LoanDocumentUploadRequest;
import com.loanplatform.loan_platform.dto.response.LoanDocumentResponse;
import com.loanplatform.loan_platform.exception.LoanApplicationNotFoundException;
import com.loanplatform.loan_platform.mapper.LoanDocumentMapper;
import com.loanplatform.loan_platform.multitenancy.TenantAware;
import com.loanplatform.loan_platform.port.outbound.KafkaEventPort;
import com.loanplatform.loan_platform.port.outbound.LoanStateMachinePort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class LoanDocumentService {

    private final LoanApplicationRepository loanApplicationRepository;
    private final LoanDocumentRepository loanDocumentRepository;
    private final LoanStateHistoryRepository loanStateHistoryRepository;
    private final LoanStateMachinePort loanStateMachinePort;
    private final KafkaEventPort kafkaEventPort;
    private final LoanDocumentMapper loanDocumentMapper;

    @TenantAware
    @Transactional(propagation = Propagation.REQUIRED)
    public LoanDocumentResponse uploadDocument(
            UUID tenantId,
            UUID borrowerId,
            UUID applicationId,
            LoanDocumentUploadRequest request
    ) {
        String requestId = UUID.randomUUID().toString();
        log.debug("Loan document upload entry tenantId={} borrowerId={} applicationId={} documentType={} requestId={}",
                tenantId, borrowerId, applicationId, request.getDocumentType(), requestId);

        LoanApplication application = loanApplicationRepository.findByIdAndTenantIdAndBorrowerId(applicationId, tenantId, borrowerId)
                .orElseThrow(() -> new LoanApplicationNotFoundException("Loan application not found: " + applicationId));

        if (application.getSelectedOfferId() == null) {
            throw new IllegalArgumentException("Selected offer is required before uploading documents");
        }
        if (application.getStatus() == LoanApplicationStatus.APPROVED || application.getStatus() == LoanApplicationStatus.REJECTED) {
            throw new IllegalStateException("Documents cannot be uploaded after final underwriting decision");
        }

        String normalizedType = request.getDocumentType().trim().toUpperCase(Locale.ROOT);
        List<LoanDocument> existingDocuments = loanDocumentRepository.findByTenantIdAndApplicationIdOrderByDocumentTypeAsc(tenantId, applicationId);
        boolean duplicateReference = existingDocuments.stream()
                .anyMatch(doc -> doc.getDocumentType().equals(normalizedType)
                        && doc.getDocumentReference().equals(request.getDocumentReference()));
        if (duplicateReference) {
            throw new IllegalArgumentException("Duplicate document upload for same application/documentType/reference");
        }

        LoanDocument document = loanDocumentRepository.save(LoanDocument.builder()
                .id(UUID.randomUUID())
                .applicationId(applicationId)
                .borrowerId(borrowerId)
                .tenantId(tenantId)
                .documentType(normalizedType)
                .documentReference(request.getDocumentReference())
                .status(LoanDocumentStatus.UPLOADED)
                .build());

        transitionToUnderVerificationIfRequired(application, requestId, "borrower:" + borrowerId);

        kafkaEventPort.publish(
                "loan.documents.uploaded",
                tenantId,
                applicationId,
                "documentId=" + document.getId() + ",documentType=" + document.getDocumentType()
        );

        log.debug("Loan document upload exit tenantId={} borrowerId={} applicationId={} documentId={} requestId={}",
                tenantId, borrowerId, applicationId, document.getId(), requestId);
        return loanDocumentMapper.toLoanDocumentResponse(document);
    }

    @TenantAware
    @Transactional(readOnly = true, propagation = Propagation.REQUIRED)
    public List<LoanDocumentResponse> getDocumentsForBorrower(UUID tenantId, UUID borrowerId, UUID applicationId) {
        loanApplicationRepository.findByIdAndTenantIdAndBorrowerId(applicationId, tenantId, borrowerId)
                .orElseThrow(() -> new LoanApplicationNotFoundException("Loan application not found: " + applicationId));

        return loanDocumentRepository.findByTenantIdAndApplicationIdOrderByDocumentTypeAsc(tenantId, applicationId).stream()
                .map(loanDocumentMapper::toLoanDocumentResponse)
                .toList();
    }

    @TenantAware
    @Transactional(readOnly = true, propagation = Propagation.REQUIRED)
    public List<LoanDocumentResponse> getDocumentsForTenant(UUID tenantId, UUID applicationId) {
        loanApplicationRepository.findByIdAndTenantId(applicationId, tenantId)
                .orElseThrow(() -> new LoanApplicationNotFoundException("Loan application not found: " + applicationId));

        return loanDocumentRepository.findByTenantIdAndApplicationIdOrderByDocumentTypeAsc(tenantId, applicationId).stream()
                .map(loanDocumentMapper::toLoanDocumentResponse)
                .toList();
    }

    @TenantAware
    @Transactional(readOnly = true, propagation = Propagation.REQUIRED)
    public long countDocuments(UUID tenantId, UUID applicationId) {
        return loanDocumentRepository.countByTenantIdAndApplicationId(tenantId, applicationId);
    }

    private void transitionToUnderVerificationIfRequired(LoanApplication application, String requestId, String changedBy) {
        if (application.getStatus() == LoanApplicationStatus.UNDER_VERIFICATION) {
            return;
        }

        LoanLifecycleState currentState = application.getLoanState();
        LoanLifecycleState nextState = loanStateMachinePort.transition(currentState, LoanLifecycleEvent.START_UNDER_VERIFICATION);
        application.setLoanState(nextState);
        application.setStatus(LoanApplicationStatus.UNDER_VERIFICATION);
        loanApplicationRepository.save(application);

        loanStateHistoryRepository.save(LoanStateHistory.builder()
                .id(UUID.randomUUID())
                .tenantId(application.getTenantId())
                .applicationId(application.getId())
                .fromState(currentState == null ? null : currentState.name())
                .toState(nextState.name())
                .event(LoanLifecycleEvent.START_UNDER_VERIFICATION.name())
                .changedBy(changedBy)
                .requestId(requestId)
                .changedAt(Instant.now())
                .build());

        kafkaEventPort.publish(
                "loan.underwriter.queue.entered",
                application.getTenantId(),
                application.getId(),
                "state=" + nextState.name()
        );
    }
}
