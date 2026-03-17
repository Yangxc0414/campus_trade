package com.campus.trade.controller;

import com.campus.trade.dto.SessionDtos;
import com.campus.trade.dto.UserDtos;
import com.campus.trade.model.UserInfo;
import com.campus.trade.service.SessionService;
import com.campus.trade.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final SessionService sessionService;

    @GetMapping("/me")
    public UserDtos.UserProfile me(@AuthenticationPrincipal UserInfo currentUser) {
        return userService.currentProfile(currentUser);
    }

    @GetMapping("/me/trade-summary")
    public UserDtos.TradeSummary tradeSummary(@AuthenticationPrincipal UserInfo currentUser) {
        return userService.tradeSummary(currentUser.getUserId());
    }

    @GetMapping("/me/sessions")
    public List<SessionDtos.SessionView> sessions(@AuthenticationPrincipal UserInfo currentUser,
                                                  HttpServletRequest request) {
        String authorizationHeader = request.getHeader("Authorization");
        String currentToken = authorizationHeader != null && authorizationHeader.startsWith("Bearer ")
            ? authorizationHeader.substring(7)
            : "";
        return sessionService.userSessions(currentUser, currentToken);
    }

    @PutMapping("/me")
    public UserDtos.UserProfile updateProfile(@AuthenticationPrincipal UserInfo currentUser,
                                              @Valid @RequestBody UserDtos.UpdateProfileRequest request) {
        return userService.updateProfile(currentUser, request);
    }

    @PutMapping("/me/password")
    public void changePassword(@AuthenticationPrincipal UserInfo currentUser,
                               @Valid @RequestBody UserDtos.ChangePasswordRequest request) {
        userService.changePassword(currentUser, request);
    }
}
