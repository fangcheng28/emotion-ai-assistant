package com.emotion.assistant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.emotion.assistant.common.BusinessException;
import com.emotion.assistant.common.JwtUtil;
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
import com.emotion.assistant.entity.User;
import com.emotion.assistant.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String CODE_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final int CODE_LENGTH = 6;
    private static final long CODE_EXPIRE_MILLIS = 10 * 60 * 1000L;
    private static final long CODE_COOLDOWN_MILLIS = 60 * 1000L;

    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<String, ResetCodeEntry> resetCodeStore = new ConcurrentHashMap<>();

    private record ResetCodeEntry(String code, long createdAtMillis, long expiresAtMillis) {}

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public AuthResponse register(RegisterRequest request) {
        String username = request.getUsername().trim();
        Long count = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username));
        if (count != null && count > 0) {
            throw new BusinessException("该用户名已被注册");
        }

        LocalDateTime now = LocalDateTime.now();
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setNickname(request.getNickname().trim());
        user.setShowSignature(false);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        userMapper.insert(user);

        String token = jwtUtil.generateToken(user.getId(), user.getUsername());
        return new AuthResponse(token, UserVO.from(user));
    }

    public AuthResponse login(LoginRequest request) {
        String username = request.getUsername().trim();
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username));
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BusinessException(401, "用户名或密码错误");
        }

        String token = jwtUtil.generateToken(user.getId(), user.getUsername());
        return new AuthResponse(token, UserVO.from(user));
    }

    public UserVO getCurrentUser(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        return UserVO.from(user);
    }

    public UserVO updateProfile(Long userId, UpdateProfileRequest request) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }

        String nickname = request.getNickname().trim();
        if (nickname.isEmpty()) {
            throw new BusinessException("昵称不能为空");
        }

        String avatar = request.getAvatar();
        if (avatar != null) {
            avatar = avatar.trim();
            if (avatar.isEmpty()) {
                avatar = null;
            }
        }

        String signature = request.getSignature();
        if (signature != null) {
            signature = signature.trim();
            if (signature.isEmpty()) {
                signature = null;
            } else if (signature.length() > 15) {
                throw new BusinessException("个性签名不能超过 15 个字");
            }
        }

        boolean showSignature = Boolean.TRUE.equals(request.getShowSignature());
        LocalDateTime now = LocalDateTime.now();

        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getId, userId)
                .set(User::getNickname, nickname)
                .set(User::getAvatar, avatar)
                .set(User::getSignature, signature)
                .set(User::getShowSignature, showSignature)
                .set(User::getUpdatedAt, now));

        user.setNickname(nickname);
        user.setAvatar(avatar);
        user.setSignature(signature);
        user.setShowSignature(showSignature);
        user.setUpdatedAt(now);
        return UserVO.from(user);
    }

    public UpdateCredentialsResponse updateCredentials(Long userId, UpdateCredentialsRequest request) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }

        boolean changed = false;
        String finalUsername = user.getUsername();

        if (request.getUsername() != null) {
            String newUsername = request.getUsername().trim();
            if (!newUsername.isEmpty() && !newUsername.equals(user.getUsername())) {
                if (newUsername.length() < 3 || newUsername.length() > 30) {
                    throw new BusinessException("用户名长度需在 3~30 个字符之间");
                }
                Long count = userMapper.selectCount(new LambdaQueryWrapper<User>()
                        .eq(User::getUsername, newUsername)
                        .ne(User::getId, userId));
                if (count != null && count > 0) {
                    throw new BusinessException("该用户名已被占用");
                }
                user.setUsername(newUsername);
                finalUsername = newUsername;
                changed = true;
            }
        }

        if (request.getPassword() != null && !request.getPassword().isEmpty()) {
            String newPassword = request.getPassword();
            if (newPassword.length() < 6 || newPassword.length() > 30) {
                throw new BusinessException("密码长度需在 6~30 个字符之间");
            }
            user.setPassword(passwordEncoder.encode(newPassword));
            changed = true;
        }

        if (changed) {
            user.setUpdatedAt(LocalDateTime.now());
            userMapper.updateById(user);
        }

        return new UpdateCredentialsResponse(changed, finalUsername);
    }

    public ResetCodeResponse sendResetCode(SendResetCodeRequest request) {
        String username = request.getUsername().trim();
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username));
        if (user == null) {
            throw new BusinessException(404, "该用户名不存在");
        }

        long now = System.currentTimeMillis();
        cleanupExpiredCodes(now);

        ResetCodeEntry existing = resetCodeStore.get(username);
        if (existing != null) {
            long elapsed = now - existing.createdAtMillis();
            if (elapsed < CODE_COOLDOWN_MILLIS) {
                long remainSec = (CODE_COOLDOWN_MILLIS - elapsed + 999) / 1000;
                throw new BusinessException(429, "获取过于频繁，请 " + remainSec + " 秒后再试");
            }
        }

        String code = generateRandomCode();
        // 覆盖写入，使旧验证码自动失效
        resetCodeStore.put(username, new ResetCodeEntry(code, now, now + CODE_EXPIRE_MILLIS));
        return new ResetCodeResponse(code, CODE_EXPIRE_MILLIS / 1000, CODE_COOLDOWN_MILLIS / 1000);
    }

    public void resetPassword(ResetPasswordRequest request) {
        String username = request.getUsername().trim();
        String newPassword = request.getNewPassword();
        String confirmPassword = request.getConfirmPassword();
        String inputCode = request.getCode().trim();

        if (!newPassword.equals(confirmPassword)) {
            throw new BusinessException("两次输入的新密码不一致");
        }

        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username));
        if (user == null) {
            throw new BusinessException(404, "该用户名不存在");
        }

        long now = System.currentTimeMillis();
        ResetCodeEntry entry = resetCodeStore.get(username);
        if (entry == null) {
            throw new BusinessException("请先获取验证码");
        }
        if (now > entry.expiresAtMillis()) {
            resetCodeStore.remove(username);
            throw new BusinessException("验证码已过期，请重新获取");
        }
        if (!entry.code().equals(inputCode)) {
            throw new BusinessException("验证码错误，请检查大小写后重试");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        resetCodeStore.remove(username);
    }

    private String generateRandomCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(CODE_CHARS.charAt(secureRandom.nextInt(CODE_CHARS.length())));
        }
        return sb.toString();
    }

    private void cleanupExpiredCodes(long now) {
        resetCodeStore.entrySet().removeIf(e -> now > e.getValue().expiresAtMillis());
    }
}
