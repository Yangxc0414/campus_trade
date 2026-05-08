package com.campus.trade.model;

import com.campus.trade.common.StatusValues;
import jakarta.persistence.Basic;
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
import java.math.BigDecimal;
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
@Table(name = "PRODUCT")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "productSeq")
    @SequenceGenerator(name = "productSeq", sequenceName = "PRODUCT_SEQ", allocationSize = 1)
    @Column(name = "PRODUCT_ID")
    private Long productId;

    @Column(name = "PRODUCT_NAME", nullable = false, length = 100)
    private String productName;

    @Column(name = "DESCRIPTION", length = 500)
    private String description;

    @Column(name = "PRICE", nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(name = "TOTAL_QUANTITY", nullable = false)
    private Integer totalQuantity;

    @Builder.Default
    @Column(name = "SOLD_QUANTITY", nullable = false)
    private Integer soldQuantity = 0;

    @Builder.Default
    @Column(name = "RESERVED_QUANTITY", nullable = false)
    private Integer reservedQuantity = 0;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "SELLER_ID")
    private UserInfo seller;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "CATEGORY_ID")
    private Category category;

    @Column(name = "STATUS", nullable = false, length = 20)
    private String status;

    @Builder.Default
    @Column(name = "LISTING_TYPE", nullable = false, length = 20)
    private String listingType = StatusValues.PRODUCT_LISTING_SALE;

    @Column(name = "CREATE_TIME")
    private LocalDateTime createTime;

    @Lob
    @Basic(fetch = FetchType.LAZY)
    @Column(name = "PRODUCT_IMAGE")
    private byte[] productImage;

    @Column(name = "IMAGE_TYPE", length = 50)
    private String imageType;

    @Column(name = "AUDIT_COMMENT", length = 200)
    private String auditComment;

    @PrePersist
    void prePersist() {
        if (createTime == null) {
            createTime = LocalDateTime.now();
        }
        if (listingType == null || listingType.isBlank()) {
            listingType = StatusValues.PRODUCT_LISTING_SALE;
        }
        if (totalQuantity == null || totalQuantity < 1) {
            totalQuantity = 1;
        }
        if (soldQuantity == null || soldQuantity < 0) {
            soldQuantity = 0;
        }
        if (reservedQuantity == null || reservedQuantity < 0) {
            reservedQuantity = 0;
        }
    }
}
