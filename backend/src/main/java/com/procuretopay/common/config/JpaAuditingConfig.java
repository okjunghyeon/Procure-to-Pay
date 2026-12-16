package com.procuretopay.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * 메인 클래스에 두면 {@code @WebMvcTest} 에서 JPA 빈이 없어 실패하므로 별도 설정으로 분리한다.
 */
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {
}
