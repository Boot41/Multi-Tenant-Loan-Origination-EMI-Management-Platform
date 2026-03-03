package com.loanplatform.loan_platform.mapper;

import com.loanplatform.loan_platform.domain.tenant.model.Tenant;
import com.loanplatform.loan_platform.dto.request.LoanProductConfigRequest;
import com.loanplatform.loan_platform.dto.response.TenantResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface TenantMapper {

    @Mapping(target = "tenantId", source = "tenant.id")
    @Mapping(target = "status", expression = "java(tenant.getStatus().name())")
    @Mapping(target = "mambuLoanProductKey", source = "tenant.mambuLoanProductId")
    @Mapping(target = "loanProductConfig", source = "loanProductConfig")
    TenantResponse toTenantResponse(Tenant tenant, LoanProductConfigRequest loanProductConfig);
}
