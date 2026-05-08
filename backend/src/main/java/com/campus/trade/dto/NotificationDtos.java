package com.campus.trade.dto;

import java.time.LocalDateTime;

public final class NotificationDtos {

    private NotificationDtos() {
    }

    public record NotificationView(
        Long notificationId,
        String title,
        String content,
        String notificationType,
        Long relatedId,
        String targetPath,
        boolean read,
        LocalDateTime createTime,
        LocalDateTime readTime
    ) {
    }

    public record NotificationUnreadCount(
        long unreadCount
    ) {
    }
}
