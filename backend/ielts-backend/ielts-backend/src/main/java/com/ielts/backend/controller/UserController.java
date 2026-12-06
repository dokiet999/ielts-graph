package com.ielts.backend.controller;

import com.ielts.backend.common.BaseResponse;
import com.ielts.backend.dto.request.ChangePasswordRequest;
import com.ielts.backend.dto.request.UpdateProfileRequest;
import com.ielts.backend.dto.response.AuthResponse;
import com.ielts.backend.dto.response.UserResponse;
import com.ielts.backend.entity.Users;
import com.ielts.backend.exception.customException.UnauthorizedException;
import com.ielts.backend.mapper.UserMapper;
import com.ielts.backend.repository.UserRepository;
import com.ielts.backend.security.DbUserDetailsService;
import com.ielts.backend.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "Users", description = "Current user profile")
public class UserController {

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final AuthService authService;

    @GetMapping("/me")
    @Operation(summary = "Get the currently authenticated user profile")
    public BaseResponse<UserResponse> getMe(@AuthenticationPrincipal UserDetails principal) {
        Users user = userRepository.findByUsername(DbUserDetailsService.normalize(principal.getUsername()))
                .orElseThrow(() -> new UnauthorizedException("Unknown user"));
        return BaseResponse.ofSuccess(userMapper.toResponse(user));
    }

    @PutMapping("/me")
    @Operation(summary = "Update the profile of the signed-in account (UC03)",
            description = "Full name, phone, avatar URL and bio. Username, email and role cannot be changed here.")
    public BaseResponse<UserResponse> updateMe(@AuthenticationPrincipal UserDetails principal,
                                               @Valid @RequestBody UpdateProfileRequest request) {
        Users user = userRepository.findByUsername(DbUserDetailsService.normalize(principal.getUsername()))
                .orElseThrow(() -> new UnauthorizedException("Unknown user"));
        user.setFullName(request.getFullName().strip());
        user.setPhone(blankToNull(request.getPhone()));
        user.setAvatarUrl(blankToNull(request.getAvatarUrl()));
        user.setBio(blankToNull(request.getBio()));
        return BaseResponse.ofSuccess(userMapper.toResponse(userRepository.save(user)));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    @PutMapping("/me/password")
    @Operation(summary = "Change the password of the signed-in account (UC04)",
            description = "Older tokens stop working. The response carries a new token for this device.")
    public BaseResponse<AuthResponse> changePassword(@AuthenticationPrincipal UserDetails principal,
                                                     @Valid @RequestBody ChangePasswordRequest request) {
        return BaseResponse.ofSuccess(authService.changePassword(principal.getUsername(), request));
    }
}
