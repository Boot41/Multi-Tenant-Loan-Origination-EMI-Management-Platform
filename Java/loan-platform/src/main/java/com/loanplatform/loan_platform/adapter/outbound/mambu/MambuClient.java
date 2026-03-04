package com.loanplatform.loan_platform.adapter.outbound.mambu;

import com.loanplatform.loan_platform.adapter.outbound.mambu.dto.MambuBranchCreateRequest;
import com.loanplatform.loan_platform.adapter.outbound.mambu.dto.MambuBranchResponse;
import com.loanplatform.loan_platform.adapter.outbound.mambu.dto.MambuClientCreateRequest;
import com.loanplatform.loan_platform.adapter.outbound.mambu.dto.MambuClientResponse;
import com.loanplatform.loan_platform.adapter.outbound.mambu.dto.MambuLoanSimulationRequest;
import com.loanplatform.loan_platform.adapter.outbound.mambu.dto.MambuLoanSimulationResponse;
import com.loanplatform.loan_platform.adapter.outbound.mambu.dto.MambuLoanProductCreateRequest;
import com.loanplatform.loan_platform.adapter.outbound.mambu.dto.MambuLoanProductResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "mambuClient", url = "${mambu.base-url}")
public interface MambuClient {

    @PostMapping("/api/v2/branches")
    MambuBranchResponse createBranch(@RequestBody MambuBranchCreateRequest request);

    @PostMapping("/api/v2/loanproducts")
    MambuLoanProductResponse createLoanProduct(@RequestBody MambuLoanProductCreateRequest request);

    @PostMapping("/api/v2/clients")
    MambuClientResponse createClient(@RequestBody MambuClientCreateRequest request);

    @PostMapping("/api/v2/loans:simulate")
    MambuLoanSimulationResponse simulateLoan(@RequestBody MambuLoanSimulationRequest request);
}
