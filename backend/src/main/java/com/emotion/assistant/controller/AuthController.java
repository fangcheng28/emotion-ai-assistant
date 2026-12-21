package com.emotion.assistant.controller;

import com.emotion.assistant.common.Result;
import com.emotion.assistant.common.UserContext;
import com.emotion.assistant.dto.AuthResponse;
import com.emotion.assistant.dto.LoginRequest;
import com.emotion.assistant.dto.RegisterRequest;
import com.emotion.assistant.dto.UserVO;
import com.emotion.assistant.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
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

    @GetMapping("/me")
    public Result<UserVO> currentUser() {
        Long userId = UserContext.getUserId();
        return Result.ok(authService.getCurrentUser(userId));
    }
}
