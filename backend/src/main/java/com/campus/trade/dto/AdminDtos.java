package com.campus.trade.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import lombok.Data;

public final class AdminDtos {

    private AdminDtos() {
    }

    @Data
    public static class RoleUpdateRequest {
        @NotBlank(message = "角色不能为空")
        private String role;
    }

    @Data
    public static class AuditRequest {
        @NotNull(message = "审核结果不能为空")
        private Boolean approved;

        @Size(max = 200, message = "审核说明不能超过200字")
        private String auditComment;
    }

    @Data
    public static class ProductStatusUpdateRequest {
        @NotBlank(message = "商品状态不能为空")
        private String status;

        @Size(max = 200, message = "处理说明不能超过200字")
        private String auditComment;
    }

    public record DashboardView(
        long userCount,
        long productCount,
        long pendingProductCount,
        long orderCount,
        long pendingReportCount,
        BigDecimal totalTradeAmount
    ) {
    }

    public record RankingItem(Long id, String name, BigDecimal amount, Long count) {
    }

    public record ImportResult(
        long totalRows,
        long successCount,
        long failureCount,
        List<String> messages
    ) {
    }
}
