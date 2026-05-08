package com.campus.trade.model;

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
    name = "SUPPORT_CONVERSATION",
    uniqueConstraints = {
        @UniqueConstraint(name = "UK_SUPPORT_CONV_USER", columnNames = {"USER_ID"})
    }
)
public class SupportConversation {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "supportConversationSeq")
    @SequenceGenerator(name = "supportConversationSeq", sequenceName = "SUPPORT_CONVERSATION_SEQ", allocationSize = 1)
    @Column(name = "CONVERSATION_ID")
    private Long conversationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "USER_ID")
    private UserInfo user;

    @Column(name = "CREATE_TIME", nullable = false)
    private LocalDateTime createTime;

    @Column(name = "LAST_MESSAGE_TIME", nullable = false)
    private LocalDateTime lastMessageTime;

    @Column(name = "LAST_MESSAGE_PREVIEW", length = 200)
    private String lastMessagePreview;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "LAST_SENDER_ID")
    private UserInfo lastSender;

    @Column(name = "USER_UNREAD_COUNT", nullable = false)
    private Integer userUnreadCount;

    @Column(name = "ADMIN_UNREAD_COUNT", nullable = false)
    private Integer adminUnreadCount;

    @Column(name = "AI_ASSISTANT_ENABLED", nullable = false)
    private Boolean aiAssistantEnabled;

    @PrePersist
    void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createTime == null) {
            createTime = now;
        }
        if (lastMessageTime == null) {
            lastMessageTime = createTime;
        }
        if (userUnreadCount == null) {
            userUnreadCount = 0;
        }
        if (adminUnreadCount == null) {
            adminUnreadCount = 0;
        }
        if (aiAssistantEnabled == null) {
            aiAssistantEnabled = Boolean.TRUE;
        }
    }
}
