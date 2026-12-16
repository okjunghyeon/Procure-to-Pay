package com.procuretopay.member.domain.member.service;

import com.procuretopay.common.exception.CustomException;
import com.procuretopay.member.security.JwtProvider;
import com.procuretopay.member.domain.member.exception.MemberException;
import com.procuretopay.member.domain.member.model.dto.request.LoginRequest;
import com.procuretopay.member.domain.member.model.dto.request.ReissueRequest;
import com.procuretopay.member.domain.member.model.dto.response.TokenResponse;
import com.procuretopay.member.domain.member.model.entity.Member;
import com.procuretopay.member.domain.member.model.entity.MemberType;
import com.procuretopay.member.domain.member.model.entity.RefreshToken;
import com.procuretopay.member.domain.member.repository.MemberRepository;
import com.procuretopay.member.domain.member.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.procuretopay.member.security.SecurityExceptionCode.INVALID_TOKEN;
import static com.procuretopay.member.domain.member.exception.MemberExceptionCode.INVALID_CREDENTIALS;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final MemberRepository memberRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;

    /**
     * 사용자 유형별 로그인 경로에서 로그인하고 토큰을 발급한다.
     *
     * @param request    아이디·비밀번호
     * @param memberType 로그인 경로의 사용자 유형 (사내 / 협력사)
     * @return Access·Refresh 토큰
     * @throws MemberException 아이디·비밀번호가 틀리거나 다른 유형의 계정이면 {@code INVALID_CREDENTIALS}
     */
    @Transactional
    public TokenResponse login(LoginRequest request, MemberType memberType) {
        Member member = memberRepository.findByLoginId(request.loginId())
                .orElseThrow(() -> new MemberException(INVALID_CREDENTIALS));

        // 다른 유형의 계정이 있다는 사실도 드러나지 않게 같은 예외를 던진다.
        if (!member.isMemberType(memberType) || !passwordEncoder.matches(request.password(), member.getPassword())) {
            throw new MemberException(INVALID_CREDENTIALS);
        }
        return issueTokens(member);
    }

    /**
     * Refresh 토큰으로 토큰을 재발급한다. 사용한 Refresh 토큰은 새 토큰으로 교체되어 다시 쓸 수 없다.
     *
     * @param request Refresh 토큰
     * @return 새 Access·Refresh 토큰
     * @throws CustomException 만료 시 {@code EXPIRED_TOKEN}, 저장된 토큰과 다르거나 회원이 없으면 {@code INVALID_TOKEN}
     */
    @Transactional
    public TokenResponse reissue(ReissueRequest request) {
        Long memberId = jwtProvider.parseRefreshToken(request.refreshToken());

        RefreshToken refreshToken = refreshTokenRepository.findByMemberId(memberId)
                .orElseThrow(() -> new CustomException(INVALID_TOKEN));
        if (!refreshToken.matches(request.refreshToken())) {
            throw new CustomException(INVALID_TOKEN);
        }

        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new CustomException(INVALID_TOKEN));
        return issueTokens(member);
    }

    /* ===== private Method ===== */

    private TokenResponse issueTokens(Member member) {
        String accessToken = jwtProvider.createAccessToken(member.getId(), member.getMemberType().name());
        String refreshToken = jwtProvider.createRefreshToken(member.getId());

        refreshTokenRepository.findByMemberId(member.getId())
                .ifPresentOrElse(
                        saved -> saved.rotate(refreshToken),
                        () -> refreshTokenRepository.save(RefreshToken.builder()
                                .memberId(member.getId())
                                .token(refreshToken)
                                .build())
                );
        return TokenResponse.of(accessToken, refreshToken);
    }
}
