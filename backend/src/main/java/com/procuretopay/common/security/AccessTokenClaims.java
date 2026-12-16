package com.procuretopay.common.security;

/**
 * Access 토큰에서 꺼낸 인증 정보.
 *
 * @param memberId   토큰 subject 의 회원 ID
 * @param memberType 사용자 유형 (사내 / 협력사)
 */
public record AccessTokenClaims(Long memberId, String memberType) {
}
