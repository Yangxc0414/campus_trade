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
@Table(name = "AGENT_DESK_SESSION")
public class AgentDeskSession {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "agentDeskSessionSeq")
    @SequenceGenerator(name = "agentDeskSessionSeq", sequenceName = "AGENT_DESK_SESSION_SEQ", allocationSize = 1)
    @Column(name = "SESSION_ID")
    private Long sessionId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "OWNER_ID")
    private UserInfo owner;

    @Column(name = "TITLE", nullable = false, length = 120)
    private String title;

    @Column(name = "CREATE_TIME", nullable = false)
    private LocalDateTime createTime;

    @Column(name = "LAST_MESSAGE_TIME", nullable = false)
    private LocalDateTime lastMessageTime;

    @Column(name = "LAST_MESSAGE_PREVIEW", length = 200)
    private String lastMessagePreview;

    @Column(name = "LAST_MESSAGE_ROLE", length = 20)
    private String lastMessageRole;

    @Column(name = "MESSAGE_COUNT", nullable = false)
    private Integer messageCount;

    @PrePersist
    void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createTime == null) {
            createTime = now;
        }
        if (lastMessageTime == null) {
            lastMessageTime = createTime;
        }
        if (messageCount == null) {
            messageCount = 0;
        }
    }
}
