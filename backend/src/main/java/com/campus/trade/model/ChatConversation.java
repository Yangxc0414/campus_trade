package com.campus.trade.model;

import com.campus.trade.common.StatusValues;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
    name = "CHAT_CONVERSATION",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "UK_CHAT_CONV_PRODUCT_BUYER",
            columnNames = {"PRODUCT_ID", "BUYER_ID", "SELLER_ID"}
        )
    }
)
public class ChatConversation {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "chatConversationSeq")
    @SequenceGenerator(name = "chatConversationSeq", sequenceName = "CHAT_CONVERSATION_SEQ", allocationSize = 1)
    @Column(name = "CONVERSATION_ID")
    private Long conversationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "PRODUCT_ID")
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "BUYER_ID")
    private UserInfo buyer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "SELLER_ID")
    private UserInfo seller;

    @Column(name = "CREATE_TIME", nullable = false)
    private LocalDateTime createTime;

    @Column(name = "LAST_MESSAGE_TIME", nullable = false)
    private LocalDateTime lastMessageTime;

    @Column(name = "LAST_MESSAGE_TYPE", nullable = false, length = 20)
    private String lastMessageType;

    @Column(name = "LAST_MESSAGE_PREVIEW", length = 200)
    private String lastMessagePreview;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "LAST_SENDER_ID")
    private UserInfo lastSender;

    @Column(name = "BUYER_UNREAD_COUNT", nullable = false)
    private Integer buyerUnreadCount;

    @Column(name = "SELLER_UNREAD_COUNT", nullable = false)
    private Integer sellerUnreadCount;

    @PrePersist
    void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createTime == null) {
            createTime = now;
        }
        if (lastMessageTime == null) {
            lastMessageTime = createTime;
        }
        if (lastMessageType == null || lastMessageType.isBlank()) {
            lastMessageType = StatusValues.CHAT_MESSAGE_SYSTEM;
        }
        if (buyerUnreadCount == null) {
            buyerUnreadCount = 0;
        }
        if (sellerUnreadCount == null) {
            sellerUnreadCount = 0;
        }
    }
}
