package com.emotion.assistant.controller;

import com.emotion.assistant.common.Result;
import com.emotion.assistant.common.UserContext;
import com.emotion.assistant.dto.AuthResponse;
import com.emotion.assistant.dto.LoginRequest;
import com.emotion.assistant.dto.RegisterRequest;
import com.emotion.assistant.dto.ResetCodeResponse;
import com.emotion.assistant.dto.ResetPasswordRequest;
import com.emotion.assistant.dto.SendResetCodeRequest;
import com.emotion.assistant.dto.UpdateCredentialsRequest;
import com.emotion.assistant.dto.UpdateCredentialsResponse;
import com.emotion.assistant.dto.UpdateProfileRequest;
import com.emotion.assistant.dto.UserVO;
import com.emotion.assistant.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户注册、登录与身份查询接口
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public Result<AuthResponse> register(@Valid @RequestBody RegisterRequest req) {
        return Result.ok(authService.register(req));
    }

    @PostMapping("/login")
    public Result<AuthResponse> login(@Valid @RequestBody LoginRequest req) {
        return Result.ok(authService.login(req));
    }

    @PostMapping("/forgot-password/code")
    public Result<ResetCodeResponse> sendResetCode(@Valid @RequestBody SendResetCodeRequest req) {
        return Result.ok(authService.sendResetCode(req));
    }

    @PostMapping("/forgot-password/reset")
    public Result<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest req) {
        authService.resetPassword(req);
        return Result.ok();
    }

    @GetMapping("/me")
    public Result<UserVO> currentUser() {
        Long userId = UserContext.getUserId();
        return Result.ok(authService.getCurrentUser(userId));
    }

    @PutMapping("/profile")
    public Result<UserVO> updateProfile(@Valid @RequestBody UpdateProfileRequest req) {
        Long userId = UserContext.getUserId();
        return Result.ok(authService.updateProfile(userId, req));
    }

    @PutMapping("/credentials")
    public Result<UpdateCredentialsResponse> updateCredentials(@Valid @RequestBody UpdateCredentialsRequest req) {
        Long userId = UserContext.getUserId();
        return Result.ok(authService.updateCredentials(userId, req));
    }
}
