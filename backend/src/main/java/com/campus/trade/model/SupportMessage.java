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
@Table(name = "SUPPORT_MESSAGE")
public class SupportMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "supportMessageSeq")
    @SequenceGenerator(name = "supportMessageSeq", sequenceName = "SUPPORT_MESSAGE_SEQ", allocationSize = 1)
    @Column(name = "MESSAGE_ID")
    private Long messageId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "CONVERSATION_ID")
    private SupportConversation conversation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "SENDER_ID")
    private UserInfo sender;

    @Column(name = "MESSAGE_TEXT", nullable = false, length = 1000)
    private String messageText;

    @Column(name = "READ_BY_COUNTERPARTY", nullable = false)
    private Boolean readByCounterparty;

    @Column(name = "READ_TIME")
    private LocalDateTime readTime;

    @Column(name = "CREATE_TIME", nullable = false)
    private LocalDateTime createTime;

    @PrePersist
    void prePersist() {
        if (createTime == null) {
            createTime = LocalDateTime.now();
        }
        if (readByCounterparty == null) {
            readByCounterparty = Boolean.FALSE;
        }
    }
}
