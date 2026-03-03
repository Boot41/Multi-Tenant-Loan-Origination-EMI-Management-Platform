package com.loanplatform.loan_platform.port.outbound;

import com.loanplatform.loan_platform.adapter.outbound.mambu.dto.MambuBranchResponse;
import com.loanplatform.loan_platform.adapter.outbound.mambu.dto.MambuLoanProductResponse;
import com.loanplatform.loan_platform.dto.request.LoanProductConfigRequest;

public interface MambuPort {
    MambuBranchResponse createBranch(String tenantId, String name);

    MambuLoanProductResponse createLoanProduct(String branchEncodedKey, LoanProductConfigRequest config);
}
