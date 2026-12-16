package com.procuretopay.common.exception;

import com.procuretopay.common.model.BaseResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GlobalExceptionHandlerTest.TestController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandlerTest.TestController.class)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @DisplayName("성공 응답의 code 에 실제 HTTP 상태 번호를 채울 수 있다.")
    @Test
    void test1() throws Exception {
        // when & then
        mockMvc.perform(post("/test/success")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"볼트\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.data").value("볼트"))
                .andExpect(jsonPath("$.message").value("생성했습니다."));
    }

    @DisplayName("CustomException 을 ErrorCode 의 상태와 errorCode 로 응답할 수 있다.")
    @Test
    void test2() throws Exception {
        // when & then
        mockMvc.perform(get("/test/custom-exception"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404))
                .andExpect(jsonPath("$.errorCode").value("TEST_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("테스트 대상을 찾을 수 없습니다."))
                .andExpect(jsonPath("$.errors").doesNotExist());
    }

    @DisplayName("@Valid 검증 실패를 INVALID_INPUT 과 필드 오류 목록으로 응답할 수 있다.")
    @Test
    void test3() throws Exception {
        // when & then
        mockMvc.perform(post("/test/success")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.errorCode").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].reason").value("이름은 필수입니다."));
    }

    @DisplayName("처리되지 않은 예외를 INTERNAL_SERVER_ERROR 로 응답할 수 있다.")
    @Test
    void test4() throws Exception {
        // when & then
        mockMvc.perform(get("/test/unexpected-exception"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.errorCode").value("INTERNAL_SERVER_ERROR"));
    }

    @RestController
    static class TestController {

        @PostMapping("/test/success")
        @ResponseStatus(HttpStatus.CREATED)
        BaseResponse<String> success(@RequestBody @Valid TestRequest request) {
            return new BaseResponse<>(request.name(), "생성했습니다.");
        }

        @GetMapping("/test/custom-exception")
        @ResponseStatus(HttpStatus.OK)
        BaseResponse<Void> customException() {
            throw new CustomException(TestErrorCode.TEST_NOT_FOUND);
        }

        @GetMapping("/test/unexpected-exception")
        @ResponseStatus(HttpStatus.OK)
        BaseResponse<Void> unexpectedException() {
            throw new IllegalStateException("unexpected");
        }
    }

    record TestRequest(@NotBlank(message = "이름은 필수입니다.") String name) {
    }

    @Getter
    @RequiredArgsConstructor
    enum TestErrorCode implements ErrorCode {

        TEST_NOT_FOUND(HttpStatus.NOT_FOUND, "테스트 대상을 찾을 수 없습니다.");

        private final HttpStatus status;
        private final String message;
    }
}
