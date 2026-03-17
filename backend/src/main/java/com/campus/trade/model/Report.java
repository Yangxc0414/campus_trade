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
@Table(name = "REPORT")
public class Report {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "reportSeq")
    @SequenceGenerator(name = "reportSeq", sequenceName = "REPORT_SEQ", allocationSize = 1)
    @Column(name = "REPORT_ID")
    private Long reportId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "REPORTER_ID")
    private UserInfo reporter;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "PRODUCT_ID")
    private Product product;

    @Column(name = "REASON", length = 500)
    private String reason;

    @Column(name = "REPORT_TIME")
    private LocalDateTime reportTime;

    @Column(name = "STATUS", nullable = false, length = 20)
    private String status;

    @Column(name = "PROCESSED_NOTE", length = 200)
    private String processedNote;

    @Column(name = "PROCESSED_TIME")
    private LocalDateTime processedTime;

    @PrePersist
    void prePersist() {
        if (reportTime == null) {
            reportTime = LocalDateTime.now();
        }
    }
}
