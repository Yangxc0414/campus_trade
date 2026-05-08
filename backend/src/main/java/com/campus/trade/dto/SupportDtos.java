package com.campus.trade.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

public final class SupportDtos {

    private SupportDtos() {
    }

    @Data
    public static class SupportMessageCreateRequest {
        @NotBlank(message = "消息内容不能为空")
        @Size(max = 1000, message = "消息内容长度不能超过1000个字符")
        private String message;

        private Boolean aiAssistantEnabled;
    }

    @Data
    public static class SupportConversationPreferenceRequest {
        @NotNull(message = "是否启用 AI 客服不能为空")
        private Boolean aiAssistantEnabled;
    }

    public record UnreadCount(
        long unreadCount
    ) {
    }

    public record SupportStreamToken(
        String token,
        LocalDateTime expireTime
    ) {
    }

    public record ConversationSummary(
        Long conversationId,
        Long requesterId,
        String requesterName,
        String requesterRole,
        LocalDateTime createTime,
        LocalDateTime lastMessageTime,
        String lastMessagePreview,
        Long lastSenderId,
        String lastSenderName,
        String lastSenderRole,
        int unreadCount,
        boolean aiAssistantEnabled
    ) {
    }

    public record SupportMessageView(
        Long messageId,
        String messageText,
        LocalDateTime createTime,
        Long senderId,
        String senderName,
        String senderRole,
        boolean self,
        boolean readByCounterparty,
        LocalDateTime readTime
    ) {
    }

    public record ConversationDetail(
        ConversationSummary conversation,
        List<SupportMessageView> messages
    ) {
    }

    public record SupportStreamEvent(
        String type,
        Long conversationId,
        LocalDateTime serverTime
    ) {
    }
}
