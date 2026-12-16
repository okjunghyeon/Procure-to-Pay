package com.procuretopay.member.domain.member.model.entity;

import com.procuretopay.common.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원당 마지막으로 발급한 Refresh 토큰 1건. 재발급 시 교체(rotation)해 이전 토큰을 무효화한다.
 */
@Entity
@Getter
@Table(name = "refresh_token")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefreshToken extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false, unique = true)
    private Long memberId;

    @Column(name = "token", nullable = false, length = 512)
    private String token;

    @Builder
    public RefreshToken(Long memberId, String token) {
        this.memberId = memberId;
        this.token = token;
    }

    /* ===== 상태 변경 ===== */

    public void rotate(String token) {
        this.token = token;
    }

    /* ===== 검증 ===== */

    public boolean matches(String token) {
        return this.token.equals(token);
    }
}
