package com.campus.trade.model;

import com.campus.trade.common.StatusValues;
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
import jakarta.persistence.PreUpdate;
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
@Table(name = "SYSTEM_NOTICE")
public class SystemNotice {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "noticeSeq")
    @SequenceGenerator(name = "noticeSeq", sequenceName = "NOTICE_SEQ", allocationSize = 1)
    @Column(name = "NOTICE_ID")
    private Long noticeId;

    @Column(name = "TITLE", nullable = false, length = 100)
    private String title;

    @Lob
    @Column(name = "CONTENT", nullable = false)
    private String content;

    @Column(name = "NOTICE_TYPE", nullable = false, length = 20)
    private String noticeType;

    @Column(name = "NOTICE_STATUS", nullable = false, length = 20)
    private String noticeStatus;

    @Column(name = "PINNED", nullable = false)
    private Integer pinned;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "CREATED_BY")
    private UserInfo createdBy;

    @Column(name = "CREATED_TIME", nullable = false)
    private LocalDateTime createdTime;

    @Column(name = "UPDATED_TIME", nullable = false)
    private LocalDateTime updatedTime;

    @PrePersist
    void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createdTime == null) {
            createdTime = now;
        }
        if (updatedTime == null) {
            updatedTime = now;
        }
        if (noticeStatus == null || noticeStatus.isBlank()) {
            noticeStatus = StatusValues.NOTICE_ACTIVE;
        }
        if (noticeType == null || noticeType.isBlank()) {
            noticeType = StatusValues.NOTICE_GENERAL;
        }
        if (pinned == null) {
            pinned = 0;
        }
    }

    @PreUpdate
    void preUpdate() {
        updatedTime = LocalDateTime.now();
    }
}
