package com.procuretopay.common.exception;

import org.springframework.http.HttpStatus;

/**
 * 도메인별 ExceptionCode enum 이 구현하는 에러 코드.
 */
public interface ErrorCode {

    HttpStatus getStatus();

    String getMessage();

    String name();

    default String getCode() {
        return name();
    }
}
