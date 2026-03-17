package com.campus.trade.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

public final class OrderDtos {

    private OrderDtos() {
    }

    @Data
    public static class CreateOrderRequest {
        @NotNull(message = "商品不能为空")
        private Long productId;

        @Min(value = 1, message = "购买数量至少为1")
        private Integer quantity = 1;
    }

    public record OrderItemView(
        Long itemId,
        Long productId,
        String productName,
        String productStatus,
        BigDecimal price,
        Integer quantity,
        Long sellerId,
        String sellerName
    ) {
    }

    public record OrderStatusLogView(
        Long logId,
        String actionType,
        String previousStatus,
        String newStatus,
        String noteText,
        LocalDateTime createTime,
        Long operatorId,
        String operatorName
    ) {
    }

    public record OrderView(
        Long orderId,
        String orderStatus,
        LocalDateTime orderTime,
        BigDecimal totalPrice,
        Long buyerId,
        String buyerName,
        List<OrderItemView> items,
        List<OrderStatusLogView> logs
    ) {
    }
}
