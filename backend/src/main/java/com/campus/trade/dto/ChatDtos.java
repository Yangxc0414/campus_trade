package com.campus.trade.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

public final class ChatDtos {

    private ChatDtos() {
    }

    @Data
    public static class ContactSellerRequest {
        @Size(max = 500, message = "\u9996\u6b21\u7559\u8a00\u957f\u5ea6\u4e0d\u80fd\u8d85\u8fc7500\u4e2a\u5b57\u7b26")
        private String message;
    }

    @Data
    public static class ChatMessageCreateRequest {
        @NotBlank(message = "\u6d88\u606f\u5185\u5bb9\u4e0d\u80fd\u4e3a\u7a7a")
        @Size(max = 1000, message = "\u6d88\u606f\u5185\u5bb9\u957f\u5ea6\u4e0d\u80fd\u8d85\u8fc71000\u4e2a\u5b57\u7b26")
        private String message;
    }

    @Data
    public static class OfferCreateRequest {
        @NotNull(message = "\u62a5\u4ef7\u4e0d\u80fd\u4e3a\u7a7a")
        @DecimalMin(value = "0.01", message = "\u62a5\u4ef7\u5fc5\u987b\u5927\u4e8e0")
        private BigDecimal price;

        @Min(value = 1, message = "\u8bae\u4ef7\u6570\u91cf\u81f3\u5c11\u4e3a1")
        private Integer quantity = 1;

        @Size(max = 200, message = "\u8bae\u4ef7\u5907\u6ce8\u957f\u5ea6\u4e0d\u80fd\u8d85\u8fc7200\u4e2a\u5b57\u7b26")
        private String note;

        private Long productId;

        private Long parentMessageId;
    }

    public record ParticipantView(
        Long userId,
        String username,
        Double rating,
        Long ratingCount
    ) {
    }

    public record ProductSummary(
        Long productId,
        String productName,
        BigDecimal price,
        String status,
        String listingType,
        Long categoryId,
        String categoryName,
        boolean singleItem,
        int availableQuantity
    ) {
    }

    public record ProductShareSnapshot(
        Long productId,
        String productName,
        BigDecimal price,
        String status,
        String categoryName
    ) {
    }

    public record ConversationSummary(
        Long conversationId,
        ProductSummary product,
        ParticipantView peer,
        String currentRole,
        String peerRole,
        LocalDateTime createTime,
        LocalDateTime lastMessageTime,
        String lastMessageType,
        String lastMessagePreview,
        int unreadCount
    ) {
    }

    public record NegotiationCardView(
        Long productId,
        String productName,
        BigDecimal price,
        Integer quantity,
        String status,
        Long parentMessageId,
        Long orderId
    ) {
    }

    public record ChatMessageView(
        Long messageId,
        String messageType,
        String messageText,
        LocalDateTime createTime,
        Long senderId,
        String senderName,
        boolean self,
        boolean readByCounterparty,
        LocalDateTime readTime,
        ProductShareSnapshot productShare,
        NegotiationCardView negotiation
    ) {
    }

    public record ConversationDetail(
        ConversationSummary conversation,
        List<ProductSummary> negotiableProducts,
        List<ChatMessageView> messages
    ) {
    }
}
