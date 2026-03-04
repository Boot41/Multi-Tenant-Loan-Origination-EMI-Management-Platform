package com.loanplatform.loan_platform.domain.loan.model;

public enum LoanLifecycleEvent {
    SUBMIT,
    SELECT_OFFER,
    EXPIRE_OFFERS,
    START_UNDER_VERIFICATION,
    APPROVE,
    DISBURSE,
    ACTIVATE_REPAYMENT,
    EMI_COLLECTED,
    EMI_RETRY_EXHAUSTED,
    PREPAY_PARTIAL_CONFIRMED,
    FORECLOSURE_CONFIRMED,
    GENERATE_NOC,
    REJECT
}
