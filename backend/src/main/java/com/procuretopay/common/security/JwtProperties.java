package com.procuretopay.common.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * @param secret                 Base64 로 인코딩한 HMAC 서명 키 (256비트 이상). application-secret.yml 에서 관리한다.
 * @param accessTokenExpiration  Access 토큰 유효 기간
 * @param refreshTokenExpiration Refresh 토큰 유효 기간
 */
@Validated
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
        @NotBlank String secret,
        @NotNull Duration accessTokenExpiration,
        @NotNull Duration refreshTokenExpiration
) {
}
