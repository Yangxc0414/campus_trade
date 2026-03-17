package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AuthDtos;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.UserRepository;
import com.campus.trade.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserService userService;
    private final SessionService sessionService;

    @Transactional
    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest request, String clientInfo, String ipAddress) {
        String username = request.getUsername().trim();
        if (userRepository.countByUsername(username) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "用户名已存在");
        }
        UserInfo user = UserInfo.builder()
            .username(username)
            .password(passwordEncoder.encode(request.getPassword()))
            .email(request.getEmail())
            .phone(request.getPhone().trim())
            .role(StatusValues.ROLE_USER)
            .build();
        UserInfo saved = userRepository.save(user);
        String token = jwtService.generateToken(saved);
        sessionService.createSession(saved, token, jwtService.extractExpiration(token), clientInfo, ipAddress);
        return new AuthDtos.AuthResponse(token, userService.toProfile(saved));
    }

    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request, String clientInfo, String ipAddress) {
        String username = request.getUsername().trim();
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(username, request.getPassword()));
        UserInfo user = userRepository.findByUsername(username)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "用户不存在"));
        String token = jwtService.generateToken(user);
        sessionService.createSession(user, token, jwtService.extractExpiration(token), clientInfo, ipAddress);
        return new AuthDtos.AuthResponse(token, userService.toProfile(user));
    }

    @Transactional
    public void logout(String authorizationHeader) {
        if (!StringUtils.hasText(authorizationHeader) || !authorizationHeader.startsWith("Bearer ")) {
            return;
        }
        sessionService.revokeToken(authorizationHeader.substring(7), "用户主动退出登录");
    }
}
