package com.procuretopay.member.domain.member.api;

import com.procuretopay.common.model.BaseResponse;
import com.procuretopay.member.domain.member.model.dto.request.LoginRequest;
import com.procuretopay.member.domain.member.model.dto.request.ReissueRequest;
import com.procuretopay.member.domain.member.model.dto.response.TokenResponse;
import com.procuretopay.member.domain.member.model.entity.MemberType;
import com.procuretopay.member.domain.member.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/internal/login")
    @ResponseStatus(HttpStatus.OK)
    public BaseResponse<TokenResponse> loginInternal(@RequestBody @Valid LoginRequest request) {
        return new BaseResponse<>(authService.login(request, MemberType.INTERNAL), "로그인했습니다.");
    }

    @PostMapping("/supplier/login")
    @ResponseStatus(HttpStatus.OK)
    public BaseResponse<TokenResponse> loginSupplier(@RequestBody @Valid LoginRequest request) {
        return new BaseResponse<>(authService.login(request, MemberType.SUPPLIER), "로그인했습니다.");
    }

    @PostMapping("/reissue")
    @ResponseStatus(HttpStatus.OK)
    public BaseResponse<TokenResponse> reissue(@RequestBody @Valid ReissueRequest request) {
        return new BaseResponse<>(authService.reissue(request), "토큰을 재발급했습니다.");
    }
}
