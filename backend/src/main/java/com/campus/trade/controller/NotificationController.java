package com.campus.trade.controller;

import com.campus.trade.dto.NotificationDtos;
import com.campus.trade.model.UserInfo;
import com.campus.trade.service.UserNotificationService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final UserNotificationService userNotificationService;

    @GetMapping
    public List<NotificationDtos.NotificationView> list(@AuthenticationPrincipal UserInfo currentUser,
                                                        @RequestParam(required = false) Integer limit) {
        return userNotificationService.listCurrentUserNotifications(currentUser, limit);
    }

    @GetMapping("/unread-count")
    public NotificationDtos.NotificationUnreadCount unreadCount(@AuthenticationPrincipal UserInfo currentUser) {
        return userNotificationService.unreadCount(currentUser);
    }

    @PutMapping("/{notificationId}/read")
    public NotificationDtos.NotificationView markRead(@PathVariable Long notificationId,
                                                      @AuthenticationPrincipal UserInfo currentUser) {
        return userNotificationService.markRead(notificationId, currentUser);
    }

    @PutMapping("/read-all")
    public void markAllRead(@AuthenticationPrincipal UserInfo currentUser) {
        userNotificationService.markAllRead(currentUser);
    }
}
