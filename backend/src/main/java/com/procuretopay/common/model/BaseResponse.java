package com.procuretopay.common.model;

/**
 * 단건 성공 응답. {@code code} 는 {@link com.procuretopay.common.config.ResponseCodeAdvice} 가 실제 HTTP 상태로 채운다.
 */
public record BaseResponse<T>(int code, T data, String message) {

    public BaseResponse(T data, String message) {
        this(0, data, message);
    }

    public BaseResponse(String message) {
        this(0, null, message);
    }

    public BaseResponse<T> withCode(int code) {
        return new BaseResponse<>(code, data, message);
    }
}
