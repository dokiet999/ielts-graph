package com.ielts.backend.controller;

import com.ielts.backend.common.BaseResponse;
import com.ielts.backend.dto.request.LoginRequest;
import com.ielts.backend.dto.request.RegisterRequest;
import com.ielts.backend.dto.response.AuthResponse;
import com.ielts.backend.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Registration and login (JWT)")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    @Operation(summary = "Register a learner or a teacher (UC01)",
            description = "A learner gets a token at once. A teacher account stays PENDING until an admin "
                    + "approves it, so no token is returned.")
    public ResponseEntity<BaseResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ofCreated(authService.register(request)));
    }

    @PostMapping("/login")
    @Operation(summary = "Log in with username and password (UC02)",
            description = "Returns a Bearer token. 401 ACCOUNT_PENDING / ACCOUNT_LOCKED for a teacher waiting for "
                    + "approval or a locked account, 429 after too many wrong passwords.")
    public BaseResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request,
                                            HttpServletRequest httpRequest) {
        return BaseResponse.ofSuccess(authService.login(request, httpRequest.getRemoteAddr()));
    }
}
