package com.procuretopay.common.config;

import com.procuretopay.common.model.BaseResponse;
import com.procuretopay.common.model.PageResponse;
import org.jspecify.annotations.Nullable;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/**
 * 성공 응답의 {@code code} 를 실제 HTTP 상태 번호로 채운다.
 * {@code @ResponseStatus}·{@code ResponseEntity} 의 상태는 본문을 쓰기 전에 응답에 반영되어 있다.
 */
@RestControllerAdvice
public class ResponseCodeAdvice implements ResponseBodyAdvice<Object> {

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public @Nullable Object beforeBodyWrite(
            @Nullable Object body,
            MethodParameter returnType,
            MediaType selectedContentType,
            Class<? extends HttpMessageConverter<?>> selectedConverterType,
            ServerHttpRequest request,
            ServerHttpResponse response
    ) {
        if (!(response instanceof ServletServerHttpResponse servletResponse)) {
            return body;
        }
        int status = servletResponse.getServletResponse().getStatus();
        if (body instanceof BaseResponse<?> baseResponse) {
            return baseResponse.withCode(status);
        }
        if (body instanceof PageResponse<?> pageResponse) {
            return pageResponse.withCode(status);
        }
        return body;
    }
}
