package com.procuretopay.member.domain.member.model.dto.response;

public record TokenResponse(String grantType, String accessToken, String refreshToken) {

    private static final String BEARER = "Bearer";

    public static TokenResponse of(String accessToken, String refreshToken) {
        return new TokenResponse(BEARER, accessToken, refreshToken);
    }
}
