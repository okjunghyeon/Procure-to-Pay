package com.procuretopay.common.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.procuretopay.common.exception.ErrorCode;

import java.util.List;

/**
 * 실패 응답. {@code errors} 는 {@code @Valid} 검증 실패 시에만 포함된다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorDetail(int code, String errorCode, String message, List<FieldErrorDetail> errors) {

    public static ErrorDetail of(ErrorCode errorCode) {
        return new ErrorDetail(errorCode.getStatus().value(), errorCode.getCode(), errorCode.getMessage(), null);
    }

    public record FieldErrorDetail(String field, Object rejectedValue, String reason) {
    }
}
