package com.loanplatform.loan_platform.adapter.outbound.stripe;

import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.Transfer;
import com.stripe.net.RequestOptions;
import com.stripe.param.TransferCreateParams;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

@Service
@Slf4j
public class StripeGatewayService {

    @Value("${app.stripe.enabled:false}")
    private boolean stripeEnabled;

    @Value("${app.stripe.api-key:}")
    private String stripeApiKey;

    @Value("${app.stripe.currency:inr}")
    private String stripeCurrency;

    public String createDisbursementTransfer(
            UUID tenantId,
            UUID applicationId,
            BigDecimal disbursementAmount,
            String destinationAccountId
    ) {
        if (!stripeEnabled) {
            return null;
        }
        if (stripeApiKey == null || stripeApiKey.isBlank()) {
            log.warn("Stripe enabled but API key is missing. Skipping transfer tenantId={} applicationId={}",
                    tenantId, applicationId);
            return null;
        }
        if (destinationAccountId == null || destinationAccountId.isBlank()) {
            log.warn("Stripe destination account is missing. Skipping transfer tenantId={} applicationId={}",
                    tenantId, applicationId);
            return null;
        }
        if (disbursementAmount == null || disbursementAmount.compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("Stripe transfer amount invalid. Skipping transfer tenantId={} applicationId={}",
                    tenantId, applicationId);
            return null;
        }

        Stripe.apiKey = stripeApiKey;

        long amountInMinorUnits = disbursementAmount
                .setScale(2, RoundingMode.HALF_UP)
                .movePointRight(2)
                .longValueExact();

        TransferCreateParams params = TransferCreateParams.builder()
                .setAmount(amountInMinorUnits)
                .setCurrency(stripeCurrency)
                .setDestination(destinationAccountId)
                .setDescription("Flow5 disbursement for application " + applicationId)
                .putMetadata("tenantId", tenantId.toString())
                .putMetadata("applicationId", applicationId.toString())
                .build();

        RequestOptions requestOptions = RequestOptions.builder()
                .setIdempotencyKey("DISB:" + applicationId + ":" + tenantId)
                .build();

        try {
            Transfer transfer = Transfer.create(params, requestOptions);
            return transfer.getId();
        } catch (StripeException ex) {
            log.error("Stripe transfer creation failed tenantId={} applicationId={}", tenantId, applicationId, ex);
            return null;
        }
    }
}
