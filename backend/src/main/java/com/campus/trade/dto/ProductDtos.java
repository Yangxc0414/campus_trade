package com.campus.trade.dto;

import jakarta.validation.constraints.DecimalMin;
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
        @NotBlank(message = "商品名称不能为空")
        @Size(max = 100, message = "商品名称长度不能超过100")
        private String productName;

        @Size(max = 500, message = "商品描述长度不能超过500")
        private String description;

        @NotNull(message = "价格不能为空")
        @DecimalMin(value = "0.01", message = "价格必须大于0")
        private BigDecimal price;

        @NotNull(message = "分类不能为空")
        private Long categoryId;

        private MultipartFile image;
    }

    public record ProductCard(
        Long productId,
        String productName,
        String description,
        BigDecimal price,
        String status,
        LocalDateTime createTime,
        String auditComment,
        Long categoryId,
        String categoryName,
        Long sellerId,
        String sellerName,
        Double sellerRating,
        boolean hasImage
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
        LocalDateTime createTime,
        String auditComment,
        CategoryDtos.CategoryView category,
        UserDtos.UserProfile seller,
        boolean hasImage,
        List<ProductAuditLogView> auditLogs
    ) {
    }
}
