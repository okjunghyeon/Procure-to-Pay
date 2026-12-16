package com.procuretopay.member.domain.member.service;

import com.procuretopay.common.exception.CustomException;
import com.procuretopay.member.security.JwtProvider;
import com.procuretopay.member.security.SecurityExceptionCode;
import com.procuretopay.member.domain.member.exception.MemberException;
import com.procuretopay.member.domain.member.exception.MemberExceptionCode;
import com.procuretopay.member.domain.member.model.dto.request.LoginRequest;
import com.procuretopay.member.domain.member.model.dto.request.ReissueRequest;
import com.procuretopay.member.domain.member.model.dto.response.TokenResponse;
import com.procuretopay.member.domain.member.model.entity.Member;
import com.procuretopay.member.domain.member.model.entity.MemberType;
import com.procuretopay.member.domain.member.model.entity.RefreshToken;
import com.procuretopay.member.domain.member.repository.MemberRepository;
import com.procuretopay.member.domain.member.repository.RefreshTokenRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtProvider jwtProvider;

    @InjectMocks
    private AuthService authService;

    @DisplayName("사내 사용자는 사내 로그인으로 토큰을 발급받을 수 있다.")
    @Test
    void test1() {
        // given
        Member member = createMember(1L, MemberType.INTERNAL);
        LoginRequest request = new LoginRequest("buyer01", "password");

        given(memberRepository.findByLoginId("buyer01")).willReturn(Optional.of(member));
        given(passwordEncoder.matches("password", "encoded")).willReturn(true);
        given(jwtProvider.createAccessToken(1L, "INTERNAL")).willReturn("access");
        given(jwtProvider.createRefreshToken(1L)).willReturn("refresh");
        given(refreshTokenRepository.findByMemberId(1L)).willReturn(Optional.empty());

        // when
        TokenResponse result = authService.login(request, MemberType.INTERNAL);

        // then
        assertThat(result.grantType()).isEqualTo("Bearer");
        assertThat(result.accessToken()).isEqualTo("access");
        assertThat(result.refreshToken()).isEqualTo("refresh");

        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @DisplayName("비밀번호가 틀리면 로그인할 수 없다.")
    @Test
    void test2() {
        // given
        Member member = createMember(1L, MemberType.INTERNAL);
        LoginRequest request = new LoginRequest("buyer01", "wrong");

        given(memberRepository.findByLoginId("buyer01")).willReturn(Optional.of(member));
        given(passwordEncoder.matches("wrong", "encoded")).willReturn(false);

        // when & then
        assertThatThrownBy(() -> authService.login(request, MemberType.INTERNAL))
                .isInstanceOf(MemberException.class)
                .extracting("errorCode")
                .isEqualTo(MemberExceptionCode.INVALID_CREDENTIALS);

        verify(jwtProvider, never()).createAccessToken(anyLong(), any());
    }

    @DisplayName("사내 사용자 계정으로 협력사 로그인을 할 수 없다.")
    @Test
    void test3() {
        // given
        Member member = createMember(1L, MemberType.INTERNAL);
        LoginRequest request = new LoginRequest("buyer01", "password");

        given(memberRepository.findByLoginId("buyer01")).willReturn(Optional.of(member));

        // when & then
        assertThatThrownBy(() -> authService.login(request, MemberType.SUPPLIER))
                .isInstanceOf(MemberException.class)
                .extracting("errorCode")
                .isEqualTo(MemberExceptionCode.INVALID_CREDENTIALS);

        verify(jwtProvider, never()).createAccessToken(anyLong(), any());
    }

    @DisplayName("저장된 Refresh 토큰으로 재발급하면 Refresh 토큰이 교체된다.")
    @Test
    void test4() {
        // given
        Member member = createMember(1L, MemberType.SUPPLIER);
        RefreshToken savedToken = RefreshToken.builder().memberId(1L).token("old-refresh").build();

        given(jwtProvider.parseRefreshToken("old-refresh")).willReturn(1L);
        given(refreshTokenRepository.findByMemberId(1L)).willReturn(Optional.of(savedToken));
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));
        given(jwtProvider.createAccessToken(1L, "SUPPLIER")).willReturn("new-access");
        given(jwtProvider.createRefreshToken(1L)).willReturn("new-refresh");

        // when
        TokenResponse result = authService.reissue(new ReissueRequest("old-refresh"));

        // then
        assertThat(result.accessToken()).isEqualTo("new-access");
        assertThat(result.refreshToken()).isEqualTo("new-refresh");
        assertThat(savedToken.getToken()).isEqualTo("new-refresh");

        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
    }

    @DisplayName("이미 교체된 Refresh 토큰으로는 재발급할 수 없다.")
    @Test
    void test5() {
        // given
        RefreshToken savedToken = RefreshToken.builder().memberId(1L).token("latest-refresh").build();

        given(jwtProvider.parseRefreshToken("old-refresh")).willReturn(1L);
        given(refreshTokenRepository.findByMemberId(1L)).willReturn(Optional.of(savedToken));

        // when & then
        assertThatThrownBy(() -> authService.reissue(new ReissueRequest("old-refresh")))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode")
                .isEqualTo(SecurityExceptionCode.INVALID_TOKEN);

        verify(jwtProvider, never()).createAccessToken(anyLong(), any());
    }

    /* ===== private Method ===== */

    private Member createMember(Long id, MemberType memberType) {
        Member member = Member.builder()
                .loginId("buyer01")
                .password("encoded")
                .name("홍길동")
                .memberType(memberType)
                .build();
        ReflectionTestUtils.setField(member, "id", id);
        return member;
    }
}
