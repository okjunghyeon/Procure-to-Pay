package com.procuretopay.member.domain.member.api;

import com.jayway.jsonpath.JsonPath;
import com.procuretopay.member.security.JwtProperties;
import com.procuretopay.member.security.JwtProvider;
import com.procuretopay.member.domain.member.model.entity.Member;
import com.procuretopay.member.domain.member.model.entity.MemberType;
import com.procuretopay.member.domain.member.repository.MemberRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 로그인 → 인증 필터 → 재발급 흐름을 실제 SecurityFilterChain 위에서 확인한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthIntegrationTest {

    private static final String PASSWORD = "password1!";
    // 인증만 통과하면 404 가 나는 경로. 401 이 아니면 인증 필터를 통과했다는 뜻이다.
    private static final String PROTECTED_PATH = "/api/protected";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtProperties jwtProperties;

    @DisplayName("사내 사용자는 사내 로그인으로 받은 Access 토큰으로 인증할 수 있다.")
    @Test
    void test1() throws Exception {
        // given
        String loginId = saveMember(MemberType.INTERNAL);

        // when
        String accessToken = JsonPath.read(login("/api/auth/internal/login", loginId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.grantType").value("Bearer"))
                .andReturn().getResponse().getContentAsString(), "$.data.accessToken");

        // then
        mockMvc.perform(get(PROTECTED_PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isNotFound());
    }

    @DisplayName("협력사 사용자 계정으로 사내 로그인을 할 수 없다.")
    @Test
    void test2() throws Exception {
        // given
        String loginId = saveMember(MemberType.SUPPLIER);

        // when & then
        login("/api/auth/internal/login", loginId)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("INVALID_CREDENTIALS"));
    }

    @DisplayName("토큰 없이 보호된 API를 호출하면 UNAUTHORIZED 로 거부된다.")
    @Test
    void test3() throws Exception {
        // when & then
        mockMvc.perform(get(PROTECTED_PATH))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));
    }

    @DisplayName("만료된 Access 토큰으로 호출하면 EXPIRED_TOKEN 으로 재인증을 요구한다.")
    @Test
    void test4() throws Exception {
        // given
        JwtProvider expiredProvider = new JwtProvider(new JwtProperties(
                jwtProperties.secret(), Duration.ofSeconds(-1), jwtProperties.refreshTokenExpiration()));
        String expiredToken = expiredProvider.createAccessToken(1L, "INTERNAL");

        // when & then
        mockMvc.perform(get(PROTECTED_PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("EXPIRED_TOKEN"));
    }

    @DisplayName("재발급에 사용한 Refresh 토큰은 다시 사용할 수 없다.")
    @Test
    void test5() throws Exception {
        // given
        String loginId = saveMember(MemberType.SUPPLIER);
        String refreshToken = JsonPath.read(login("/api/auth/supplier/login", loginId)
                .andReturn().getResponse().getContentAsString(), "$.data.refreshToken");

        // when
        reissue(refreshToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());

        // then
        reissue(refreshToken)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("INVALID_TOKEN"));
    }

    /* ===== private Method ===== */

    private String saveMember(MemberType memberType) {
        String loginId = "user-" + UUID.randomUUID().toString().substring(0, 8);
        memberRepository.save(Member.builder()
                .loginId(loginId)
                .password(passwordEncoder.encode(PASSWORD))
                .name("테스트")
                .memberType(memberType)
                .build());
        return loginId;
    }

    private ResultActions login(String path, String loginId) throws Exception {
        return mockMvc.perform(post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"loginId\":\"%s\",\"password\":\"%s\"}".formatted(loginId, PASSWORD)));
    }

    private ResultActions reissue(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/auth/reissue")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"%s\"}".formatted(refreshToken)));
    }
}
