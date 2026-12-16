package com.procuretopay.common.security;

import com.procuretopay.common.exception.CustomException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.util.Date;
import java.util.UUID;

import static com.procuretopay.common.security.SecurityExceptionCode.EXPIRED_TOKEN;
import static com.procuretopay.common.security.SecurityExceptionCode.INVALID_TOKEN;

@Component
public class JwtProvider {

    private static final String CATEGORY_CLAIM = "category";
    private static final String MEMBER_TYPE_CLAIM = "memberType";
    private static final String ACCESS_CATEGORY = "access";
    private static final String REFRESH_CATEGORY = "refresh";

    private final SecretKey secretKey;
    private final Duration accessTokenExpiration;
    private final Duration refreshTokenExpiration;

    public JwtProvider(JwtProperties properties) {
        this.secretKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(properties.secret()));
        this.accessTokenExpiration = properties.accessTokenExpiration();
        this.refreshTokenExpiration = properties.refreshTokenExpiration();
    }

    public String createAccessToken(Long memberId, String memberType) {
        return Jwts.builder()
                .subject(String.valueOf(memberId))
                .claim(CATEGORY_CLAIM, ACCESS_CATEGORY)
                .claim(MEMBER_TYPE_CLAIM, memberType)
                .issuedAt(new Date())
                .expiration(expiresAt(accessTokenExpiration))
                .signWith(secretKey)
                .compact();
    }

    public String createRefreshToken(Long memberId) {
        return Jwts.builder()
                .subject(String.valueOf(memberId))
                .claim(CATEGORY_CLAIM, REFRESH_CATEGORY)
                // 같은 초에 재발급해도 이전 토큰과 달라야 교체(rotation)가 의미 있다.
                .id(UUID.randomUUID().toString())
                .issuedAt(new Date())
                .expiration(expiresAt(refreshTokenExpiration))
                .signWith(secretKey)
                .compact();
    }

    /**
     * Access 토큰을 검증하고 인증 정보를 꺼낸다.
     *
     * @param token Access 토큰
     * @return 회원 ID와 사용자 유형
     * @throws CustomException 만료 시 {@code EXPIRED_TOKEN}, 서명 불일치·형식 오류·Refresh 토큰이면 {@code INVALID_TOKEN}
     */
    public AccessTokenClaims parseAccessToken(String token) {
        Claims claims = parse(token, ACCESS_CATEGORY);
        return new AccessTokenClaims(Long.valueOf(claims.getSubject()), claims.get(MEMBER_TYPE_CLAIM, String.class));
    }

    /**
     * Refresh 토큰을 검증하고 회원 ID를 꺼낸다.
     *
     * @param token Refresh 토큰
     * @return 회원 ID
     * @throws CustomException 만료 시 {@code EXPIRED_TOKEN}, 서명 불일치·형식 오류·Access 토큰이면 {@code INVALID_TOKEN}
     */
    public Long parseRefreshToken(String token) {
        return Long.valueOf(parse(token, REFRESH_CATEGORY).getSubject());
    }

    /* ===== private Method ===== */

    private Claims parse(String token, String category) {
        Claims claims;
        try {
            claims = Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (ExpiredJwtException e) {
            throw new CustomException(EXPIRED_TOKEN);
        } catch (JwtException | IllegalArgumentException e) {
            throw new CustomException(INVALID_TOKEN);
        }
        // Access·Refresh 토큰을 서로 대신 쓰지 못하게 용도를 확인한다.
        if (!category.equals(claims.get(CATEGORY_CLAIM, String.class))) {
            throw new CustomException(INVALID_TOKEN);
        }
        return claims;
    }

    private Date expiresAt(Duration expiration) {
        return new Date(System.currentTimeMillis() + expiration.toMillis());
    }
}
