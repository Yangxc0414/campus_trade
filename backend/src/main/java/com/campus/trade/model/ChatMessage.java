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
@Table(name = "CHAT_MESSAGE")
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "chatMessageSeq")
    @SequenceGenerator(name = "chatMessageSeq", sequenceName = "CHAT_MESSAGE_SEQ", allocationSize = 1)
    @Column(name = "MESSAGE_ID")
    private Long messageId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "CONVERSATION_ID")
    private ChatConversation conversation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "SENDER_ID")
    private UserInfo sender;

    @Column(name = "MESSAGE_TYPE", nullable = false, length = 20)
    private String messageType;

    @Column(name = "MESSAGE_TEXT", length = 1000)
    private String messageText;

    @Column(name = "SHARE_PRODUCT_ID")
    private Long shareProductId;

    @Column(name = "SHARE_PRODUCT_NAME", length = 100)
    private String shareProductName;

    @Column(name = "SHARE_PRODUCT_PRICE", precision = 10, scale = 2)
    private BigDecimal shareProductPrice;

    @Column(name = "SHARE_PRODUCT_STATUS", length = 20)
    private String shareProductStatus;

    @Column(name = "SHARE_CATEGORY_NAME", length = 50)
    private String shareCategoryName;

    @Column(name = "OFFER_PRICE", precision = 10, scale = 2)
    private BigDecimal offerPrice;

    @Column(name = "OFFER_PRODUCT_ID")
    private Long offerProductId;

    @Column(name = "OFFER_PRODUCT_NAME", length = 100)
    private String offerProductName;

    @Column(name = "OFFER_QUANTITY")
    private Integer offerQuantity;

    @Column(name = "OFFER_STATUS", length = 20)
    private String offerStatus;

    @Column(name = "OFFER_PARENT_MESSAGE_ID")
    private Long offerParentMessageId;

    @Column(name = "OFFER_ORDER_ID")
    private Long offerOrderId;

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
