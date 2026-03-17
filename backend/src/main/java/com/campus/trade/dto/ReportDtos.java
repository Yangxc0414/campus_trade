package com.campus.trade.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import lombok.Data;

public final class ReportDtos {

    private ReportDtos() {
    }

    @Data
    public static class ReportCreateRequest {
        @NotBlank(message = "举报原因不能为空")
        @Size(max = 500, message = "举报原因不能超过500字")
        private String reason;
    }

    @Data
    public static class ReportProcessRequest {
        @NotNull(message = "处理结果不能为空")
        private Boolean approved;

        @Size(max = 200, message = "处理说明不能超过200字")
        private String note;
    }

    public record ReportView(
        Long reportId,
        Long reporterId,
        String reporterName,
        Long productId,
        String productName,
        Long sellerId,
        String sellerName,
        String reason,
        String status,
        String processedNote,
        LocalDateTime reportTime,
        LocalDateTime processedTime
    ) {
    }
}
