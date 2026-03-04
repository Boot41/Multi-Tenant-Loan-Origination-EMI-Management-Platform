package com.loanplatform.loan_platform.adapter.inbound.rest;

import com.fasterxml.jackson.databind.JsonNode;
import com.loanplatform.loan_platform.domain.loan.service.DisbursementService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/webhooks")
@RequiredArgsConstructor
@Slf4j
public class StripeWebhookController {

    private final DisbursementService disbursementService;

    @PostMapping("/stripe")
    public ResponseEntity<java.util.Map<String, Object>> handleStripeWebhook(@RequestBody JsonNode payload) {
        String eventType = payload.path("type").asText();

        if ("transfer.failed".equals(eventType) || "payout.failed".equals(eventType)) {
            JsonNode metadata = payload.path("data").path("object").path("metadata");
            String tenantIdRaw = metadata.path("tenantId").asText(null);
            String applicationIdRaw = metadata.path("applicationId").asText(null);
            String failureReason = payload.path("data").path("object").path("failure_message").asText("Transfer failed");

            if (tenantIdRaw != null && applicationIdRaw != null) {
                try {
                    UUID tenantId = UUID.fromString(tenantIdRaw);
                    UUID applicationId = UUID.fromString(applicationIdRaw);
                    disbursementService.handleTransferFailed(tenantId, applicationId, failureReason);
                } catch (IllegalArgumentException ex) {
                    log.warn("Ignoring stripe webhook due to invalid metadata tenantId={} applicationId={}",
                            tenantIdRaw, applicationIdRaw);
                }
            }
        }

        return ResponseEntity.ok(java.util.Map.of("received", true));
    }
}
