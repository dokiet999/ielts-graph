package com.ielts.backend.service;

import com.ielts.backend.dto.request.ChangePasswordRequest;
import com.ielts.backend.dto.request.LoginRequest;
import com.ielts.backend.dto.request.RegisterRequest;
import com.ielts.backend.dto.response.AuthResponse;

/** UC01 register, UC02 login, UC04 change password. Logout (UC03) is client side: the app drops its token. */
public interface AuthService {

    AuthResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request, String clientIp);

    AuthResponse changePassword(String username, ChangePasswordRequest request);
}
