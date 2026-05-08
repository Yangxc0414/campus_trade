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
@Table(name = "USER_NOTIFICATION")
public class UserNotification {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "userNotificationSeq")
    @SequenceGenerator(name = "userNotificationSeq", sequenceName = "USER_NOTIFICATION_SEQ", allocationSize = 1)
    @Column(name = "NOTIFICATION_ID")
    private Long notificationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "USER_ID")
    private UserInfo user;

    @Column(name = "TITLE", nullable = false, length = 100)
    private String title;

    @Column(name = "CONTENT", nullable = false, length = 500)
    private String content;

    @Column(name = "NOTIFICATION_TYPE", nullable = false, length = 30)
    private String notificationType;

    @Column(name = "RELATED_ID")
    private Long relatedId;

    @Column(name = "TARGET_PATH", length = 200)
    private String targetPath;

    @Column(name = "READ_STATUS", nullable = false)
    private Integer readStatus;

    @Column(name = "CREATE_TIME", nullable = false)
    private LocalDateTime createTime;

    @Column(name = "READ_TIME")
    private LocalDateTime readTime;

    @PrePersist
    void prePersist() {
        if (readStatus == null) {
            readStatus = 0;
        }
        if (createTime == null) {
            createTime = LocalDateTime.now();
        }
    }
}
