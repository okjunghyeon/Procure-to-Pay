package com.procuretopay.member.security;

import com.procuretopay.common.exception.ErrorCode;
import com.procuretopay.common.model.ErrorDetail;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 필터 단계의 인증·인가 실패를 {@link ErrorDetail} 형식으로 응답한다.
 * 컨트롤러 밖에서 발생해 GlobalExceptionHandler 가 처리하지 못하는 경우다.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        Object errorCode = request.getAttribute(JwtAuthenticationFilter.EXCEPTION_ATTRIBUTE);
        if (errorCode instanceof ErrorCode jwtErrorCode) {
            write(response, jwtErrorCode);
            return;
        }
        write(response, SecurityExceptionCode.UNAUTHORIZED);
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        write(response, SecurityExceptionCode.FORBIDDEN);
    }

    /* ===== private Method ===== */

    private void write(HttpServletResponse response, ErrorCode errorCode) throws IOException {
        response.setStatus(errorCode.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), ErrorDetail.of(errorCode));
    }
}
