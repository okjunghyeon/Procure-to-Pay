package com.procuretopay.member.domain.member.model.dto.request;

import jakarta.validation.constraints.NotBlank;

public record ReissueRequest(
        @NotBlank(message = "Refresh 토큰은 필수입니다.")
        String refreshToken
) {
}
