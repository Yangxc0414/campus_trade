package com.campus.trade.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

public final class ProductDtos {

    private ProductDtos() {
    }

    @Data
    public static class ProductForm {
        @NotBlank(message = "\u5546\u54c1\u540d\u79f0\u4e0d\u80fd\u4e3a\u7a7a")
        @Size(max = 100, message = "\u5546\u54c1\u540d\u79f0\u957f\u5ea6\u4e0d\u80fd\u8d85\u8fc7100")
        private String productName;

        @Size(max = 500, message = "\u5546\u54c1\u63cf\u8ff0\u957f\u5ea6\u4e0d\u80fd\u8d85\u8fc7500")
        private String description;

        @NotNull(message = "\u4ef7\u683c\u4e0d\u80fd\u4e3a\u7a7a")
        @DecimalMin(value = "0.01", message = "\u4ef7\u683c\u5fc5\u987b\u5927\u4e8e0")
        private BigDecimal price;

        @NotNull(message = "\u5206\u7c7b\u4e0d\u80fd\u4e3a\u7a7a")
        private Long categoryId;

        private String listingType;

        private Boolean singleItem = Boolean.TRUE;

        @Min(value = 1, message = "\u5546\u54c1\u6570\u91cf\u81f3\u5c11\u4e3a1")
        private Integer totalQuantity;

        private MultipartFile image;
    }

    public record ProductCard(
        Long productId,
        String productName,
        String description,
        BigDecimal price,
        String status,
        String listingType,
        LocalDateTime createTime,
        String auditComment,
        Long categoryId,
        String categoryName,
        Long sellerId,
        String sellerName,
        Double sellerRating,
        Long sellerRatingCount,
        boolean hasImage,
        boolean singleItem,
        Integer totalQuantity,
        Integer soldQuantity,
        Integer reservedQuantity,
        Integer availableQuantity
    ) {
    }

    public record ProductAuditLogView(
        Long logId,
        String actionType,
        String previousStatus,
        String newStatus,
        String commentText,
        LocalDateTime createTime,
        Long operatorId,
        String operatorName
    ) {
    }

    public record ProductDetail(
        Long productId,
        String productName,
        String description,
        BigDecimal price,
        String status,
        String listingType,
        LocalDateTime createTime,
        String auditComment,
        CategoryDtos.CategoryView category,
        UserDtos.UserProfile seller,
        boolean hasImage,
        boolean singleItem,
        Integer totalQuantity,
        Integer soldQuantity,
        Integer reservedQuantity,
        Integer availableQuantity,
        List<ProductAuditLogView> auditLogs,
        boolean canReview
    ) {
    }
}
