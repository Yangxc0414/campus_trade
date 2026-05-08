package com.campus.trade.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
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
@Table(name = "AGENT_DESK_MESSAGE")
public class AgentDeskMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "agentDeskMessageSeq")
    @SequenceGenerator(name = "agentDeskMessageSeq", sequenceName = "AGENT_DESK_MESSAGE_SEQ", allocationSize = 1)
    @Column(name = "MESSAGE_ID")
    private Long messageId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "SESSION_ID")
    private AgentDeskSession session;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "SENDER_ID")
    private UserInfo sender;

    @Column(name = "MESSAGE_ROLE", nullable = false, length = 20)
    private String messageRole;

    @Column(name = "MESSAGE_TEXT", nullable = false, length = 2000)
    private String messageText;

    @Column(name = "MESSAGE_INTENT", length = 40)
    private String messageIntent;

    @Lob
    @Column(name = "PAYLOAD_JSON")
    private String payloadJson;

    @Column(name = "CREATE_TIME", nullable = false)
    private LocalDateTime createTime;

    @PrePersist
    void prePersist() {
        if (createTime == null) {
            createTime = LocalDateTime.now();
        }
    }
}
