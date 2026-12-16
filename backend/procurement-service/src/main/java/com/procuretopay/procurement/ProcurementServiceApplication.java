package com.procuretopay.procurement;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// common-web 의 응답·예외 처리 빈(ResponseCodeAdvice, GlobalExceptionHandler, JPA Auditing)을 함께 스캔한다.
@SpringBootApplication(scanBasePackages = {"com.procuretopay.procurement", "com.procuretopay.common"})
public class ProcurementServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ProcurementServiceApplication.class, args);
    }

}
