package com.procuretopay.member.security;

import com.procuretopay.common.exception.CustomException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtProviderTest {

    private static final String SECRET = "dGVzdC1qd3Qtc2VjcmV0LWtleS1mb3ItcHJvY3VyZS10by1wYXk=";
    private static final String OTHER_SECRET = "b3RoZXItand0LXNlY3JldC1rZXktZm9yLXByb2N1cmUtdG8tcGF5";

    private final JwtProvider jwtProvider = createProvider(SECRET, Duration.ofMinutes(30));

    @DisplayName("Access 토큰에서 회원 ID와 사용자 유형을 꺼낼 수 있다.")
    @Test
    void test1() {
        // given
        String token = jwtProvider.createAccessToken(1L, "SUPPLIER");

        // when
        AccessTokenClaims claims = jwtProvider.parseAccessToken(token);

        // then
        assertThat(claims.memberId()).isEqualTo(1L);
        assertThat(claims.memberType()).isEqualTo("SUPPLIER");
    }

    @DisplayName("만료된 Access 토큰은 EXPIRED_TOKEN 으로 거부된다.")
    @Test
    void test2() {
        // given
        JwtProvider expiredProvider = createProvider(SECRET, Duration.ofSeconds(-1));
        String token = expiredProvider.createAccessToken(1L, "INTERNAL");

        // when & then
        assertThatThrownBy(() -> jwtProvider.parseAccessToken(token))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode")
                .isEqualTo(SecurityExceptionCode.EXPIRED_TOKEN);
    }

    @DisplayName("다른 키로 서명한 토큰은 INVALID_TOKEN 으로 거부된다.")
    @Test
    void test3() {
        // given
        String token = createProvider(OTHER_SECRET, Duration.ofMinutes(30)).createAccessToken(1L, "INTERNAL");

        // when & then
        assertThatThrownBy(() -> jwtProvider.parseAccessToken(token))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode")
                .isEqualTo(SecurityExceptionCode.INVALID_TOKEN);
    }

    @DisplayName("Refresh 토큰은 Access 토큰으로 쓸 수 없다.")
    @Test
    void test4() {
        // given
        String refreshToken = jwtProvider.createRefreshToken(1L);

        // when & then
        assertThatThrownBy(() -> jwtProvider.parseAccessToken(refreshToken))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode")
                .isEqualTo(SecurityExceptionCode.INVALID_TOKEN);
    }

    @DisplayName("Refresh 토큰에서 회원 ID를 꺼낼 수 있다.")
    @Test
    void test5() {
        // given
        String refreshToken = jwtProvider.createRefreshToken(7L);

        // when
        Long memberId = jwtProvider.parseRefreshToken(refreshToken);

        // then
        assertThat(memberId).isEqualTo(7L);
    }

    /* ===== private Method ===== */

    private static JwtProvider createProvider(String secret, Duration accessTokenExpiration) {
        return new JwtProvider(new JwtProperties(secret, accessTokenExpiration, Duration.ofDays(14)));
    }
}
