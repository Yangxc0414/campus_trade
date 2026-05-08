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
@Table(name = "REVIEW")
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "reviewSeq")
    @SequenceGenerator(name = "reviewSeq", sequenceName = "REVIEW_SEQ", allocationSize = 1)
    @Column(name = "REVIEW_ID")
    private Long reviewId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "USER_ID")
    private UserInfo user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "PRODUCT_ID")
    private Product product;

    @Column(name = "RATING", nullable = false)
    private Integer rating;

    @Column(name = "DESCRIPTION_MATCH_SCORE")
    private Integer descriptionMatchScore;

    @Column(name = "COMMUNICATION_SCORE")
    private Integer communicationScore;

    @Column(name = "PUNCTUALITY_SCORE")
    private Integer punctualityScore;

    @Column(name = "COMMENT_TEXT", length = 500)
    private String comment;

    @Column(name = "REVIEW_TIME")
    private LocalDateTime reviewTime;

    @PrePersist
    void prePersist() {
        if (reviewTime == null) {
            reviewTime = LocalDateTime.now();
        }
    }
}
