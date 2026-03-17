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
@Table(name = "USER_SESSION")
public class UserSession {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sessionSeq")
    @SequenceGenerator(name = "sessionSeq", sequenceName = "SESSION_SEQ", allocationSize = 1)
    @Column(name = "SESSION_ID")
    private Long sessionId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "USER_ID")
    private UserInfo user;

    @Column(name = "TOKEN", nullable = false, unique = true, length = 2000)
    private String token;

    @Column(name = "LOGIN_TIME", nullable = false)
    private LocalDateTime loginTime;

    @Column(name = "EXPIRE_TIME", nullable = false)
    private LocalDateTime expireTime;

    @Column(name = "STATUS", nullable = false, length = 20)
    private String status;

    @Column(name = "LOGOUT_TIME")
    private LocalDateTime logoutTime;

    @Column(name = "REVOKE_REASON", length = 200)
    private String revokeReason;

    @Column(name = "CLIENT_INFO", length = 500)
    private String clientInfo;

    @Column(name = "IP_ADDRESS", length = 64)
    private String ipAddress;

    @PrePersist
    void prePersist() {
        if (loginTime == null) {
            loginTime = LocalDateTime.now();
        }
        if (status == null || status.isBlank()) {
            status = StatusValues.SESSION_ACTIVE;
        }
    }
}
