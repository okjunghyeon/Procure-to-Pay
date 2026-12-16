package com.procuretopay.member.security;

import com.procuretopay.common.exception.CustomException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Authorization 헤더의 Bearer 토큰으로 인증 정보를 설정한다.
 * 토큰 오류는 여기서 응답하지 않고 요청 속성에 담아 {@link JwtAuthenticationEntryPoint} 가 응답하게 한다.
 * 빈으로 등록하면 서블릿 필터로도 자동 등록되어 두 번 실행되므로 SecurityConfig 에서 직접 생성한다.
 */
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String EXCEPTION_ATTRIBUTE = "jwtException";

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String AUTHORITY_PREFIX = "TYPE_";

    private final JwtProvider jwtProvider;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            try {
                AccessTokenClaims claims = jwtProvider.parseAccessToken(header.substring(BEARER_PREFIX.length()));
                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                        claims.memberId(),
                        null,
                        List.of(new SimpleGrantedAuthority(AUTHORITY_PREFIX + claims.memberType()))
                );
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (CustomException e) {
                request.setAttribute(EXCEPTION_ATTRIBUTE, e.getErrorCode());
            }
        }
        filterChain.doFilter(request, response);
    }
}
