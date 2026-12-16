package com.procuretopay.common.exception;

import com.procuretopay.common.model.ErrorDetail;
import com.procuretopay.common.model.ErrorDetail.FieldErrorDetail;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(CustomException.class)
    public ResponseEntity<ErrorDetail> handleCustomException(CustomException e) {
        return toResponse(e.getErrorCode());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorDetail> handleMethodArgumentNotValid(MethodArgumentNotValidException e) {
        List<FieldErrorDetail> errors = e.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldErrorDetail(error.getField(), error.getRejectedValue(), error.getDefaultMessage()))
                .toList();
        CommonErrorCode errorCode = CommonErrorCode.INVALID_INPUT;
        ErrorDetail body = new ErrorDetail(errorCode.getStatus().value(), errorCode.getCode(), errorCode.getMessage(), errors);
        return ResponseEntity.status(errorCode.getStatus()).body(body);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ErrorDetail> handleInvalidRequest(Exception e) {
        return toResponse(CommonErrorCode.INVALID_INPUT);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorDetail> handleNoResourceFound(NoResourceFoundException e) {
        return toResponse(CommonErrorCode.RESOURCE_NOT_FOUND);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorDetail> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        return toResponse(CommonErrorCode.METHOD_NOT_ALLOWED);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorDetail> handleException(Exception e) {
        log.error("처리되지 않은 예외가 발생했습니다.", e);
        return toResponse(CommonErrorCode.INTERNAL_SERVER_ERROR);
    }

    /* ===== private Method ===== */

    private ResponseEntity<ErrorDetail> toResponse(ErrorCode errorCode) {
        return ResponseEntity.status(errorCode.getStatus()).body(ErrorDetail.of(errorCode));
    }

    /**
     * 특정 도메인에 속하지 않는 요청 오류. common 이 도메인 ExceptionCode 를 알지 않도록 핸들러 안에 둔다.
     */
    @Getter
    @RequiredArgsConstructor
    private enum CommonErrorCode implements ErrorCode {

        // ===== 400 Bad Request =====
        INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),

        // ===== 404 Not Found =====
        RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 경로를 찾을 수 없습니다."),

        // ===== 405 Method Not Allowed =====
        METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 HTTP 메서드입니다."),

        // ===== 500 Internal Server Error =====
        INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류가 발생했습니다.");

        private final HttpStatus status;
        private final String message;
    }
}
