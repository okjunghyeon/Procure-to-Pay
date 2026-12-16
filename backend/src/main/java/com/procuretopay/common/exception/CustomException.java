package com.procuretopay.common.exception;

import lombok.Getter;

/**
 * 모든 도메인 예외의 상위 클래스. 각 도메인은 {@code {Domain}Exception extends CustomException} 으로 사용한다.
 */
@Getter
public class CustomException extends RuntimeException {

    private final ErrorCode errorCode;

    public CustomException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }
}
