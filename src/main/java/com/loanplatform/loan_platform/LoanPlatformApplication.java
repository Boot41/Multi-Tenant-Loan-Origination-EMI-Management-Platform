package com.loanplatform.loan_platform;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class LoanPlatformApplication {

    public static void main(String[] args) {
        SpringApplication.run(LoanPlatformApplication.class, args);
    }
}
