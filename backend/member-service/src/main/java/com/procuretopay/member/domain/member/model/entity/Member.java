package com.procuretopay.member.domain.member.model.entity;

import com.procuretopay.common.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 사내 사용자와 협력사 사용자를 {@link MemberType} 으로 구분한다.
 * 협력사는 별도 Aggregate 이므로 ID({@code supplierId})로만 참조한다.
 */
@Entity
@Getter
@Table(name = "member")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "login_id", nullable = false, unique = true, length = 50)
    private String loginId;

    @Column(name = "password", nullable = false)
    private String password;

    @Column(name = "name", nullable = false, length = 50)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "member_type", nullable = false, length = 20)
    private MemberType memberType;

    // TODO: 협력사 기준정보(#9) 구현 후 협력사 사용자 생성 시 필수 검증
    @Column(name = "supplier_id")
    private Long supplierId;

    @Builder
    public Member(String loginId, String password, String name, MemberType memberType, Long supplierId) {
        this.loginId = loginId;
        this.password = password;
        this.name = name;
        this.memberType = memberType;
        this.supplierId = supplierId;
    }

    /* ===== 검증 ===== */

    public boolean isMemberType(MemberType memberType) {
        return this.memberType == memberType;
    }
}
