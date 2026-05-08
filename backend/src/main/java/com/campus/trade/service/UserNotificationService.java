package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.dto.NotificationDtos;
import com.campus.trade.model.UserInfo;
import com.campus.trade.model.UserNotification;
import com.campus.trade.repository.UserNotificationRepository;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserNotificationService {

    private final UserNotificationRepository userNotificationRepository;

    public List<NotificationDtos.NotificationView> listCurrentUserNotifications(UserInfo currentUser, Integer limit) {
        ensureAuthenticated(currentUser);
        int maxItems = limit == null ? 10 : Math.max(1, Math.min(limit, 50));
        return userNotificationRepository.findByUserUserIdOrderByCreateTimeDescNotificationIdDesc(currentUser.getUserId())
            .stream()
            .limit(maxItems)
            .map(this::toView)
            .toList();
    }

    public NotificationDtos.NotificationUnreadCount unreadCount(UserInfo currentUser) {
        ensureAuthenticated(currentUser);
        long unreadCount = userNotificationRepository.countByUserUserIdAndReadStatus(currentUser.getUserId(), 0);
        return new NotificationDtos.NotificationUnreadCount(unreadCount);
    }

    @Transactional
    public NotificationDtos.NotificationView markRead(Long notificationId, UserInfo currentUser) {
        ensureAuthenticated(currentUser);
        UserNotification notification = requireNotification(notificationId);
        if (!notification.getUser().getUserId().equals(currentUser.getUserId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "无权操作该通知");
        }
        if (notification.getReadStatus() == null || notification.getReadStatus() == 0) {
            notification.setReadStatus(1);
            notification.setReadTime(LocalDateTime.now());
        }
        return toView(userNotificationRepository.save(notification));
    }

    @Transactional
    public void markAllRead(UserInfo currentUser) {
        ensureAuthenticated(currentUser);
        userNotificationRepository.markAllRead(currentUser.getUserId());
    }

    @Transactional
    public void notifyUser(UserInfo recipient,
                           String title,
                           String content,
                           String notificationType,
                           Long relatedId,
                           String targetPath) {
        if (recipient == null || !StringUtils.hasText(title) || !StringUtils.hasText(content) || !StringUtils.hasText(notificationType)) {
            return;
        }
        userNotificationRepository.save(UserNotification.builder()
            .user(recipient)
            .title(title.trim())
            .content(content.trim())
            .notificationType(notificationType.trim())
            .relatedId(relatedId)
            .targetPath(StringUtils.hasText(targetPath) ? targetPath.trim() : null)
            .readStatus(0)
            .build());
    }

    private UserNotification requireNotification(Long notificationId) {
        return userNotificationRepository.findByNotificationId(notificationId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "通知不存在"));
    }

    private void ensureAuthenticated(UserInfo currentUser) {
        if (currentUser == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "请先登录");
        }
    }

    private NotificationDtos.NotificationView toView(UserNotification notification) {
        return new NotificationDtos.NotificationView(
            notification.getNotificationId(),
            notification.getTitle(),
            notification.getContent(),
            notification.getNotificationType(),
            notification.getRelatedId(),
            notification.getTargetPath(),
            notification.getReadStatus() != null && notification.getReadStatus() == 1,
            notification.getCreateTime(),
            notification.getReadTime()
        );
    }
}
