package com.campus.trade.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

public final class UserDtos {

    private UserDtos() {
    }

    @Data
    public static class UpdateProfileRequest {
        @Email(message = "邮箱格式不正确")
        private String email;

        @NotBlank(message = "手机号不能为空")
        @Size(max = 20, message = "手机号长度不能超过20")
        @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
        private String phone;
    }

    @Data
    public static class ChangePasswordRequest {
        @NotBlank(message = "旧密码不能为空")
        private String oldPassword;

        @NotBlank(message = "新密码不能为空")
        @Size(min = 6, max = 20, message = "新密码长度需要在6到20位之间")
        private String newPassword;
    }

    public record ReputationSummary(
        Double rating,
        long ratingCount,
        Double descriptionMatchRating,
        Double communicationRating,
        Double punctualityRating,
        long positiveReviewCount,
        Double positiveReviewRate,
        long lowRatingReviewCount,
        Double lowRatingReviewRate,
        long sellerOrderCount,
        long completedTradeCount,
        long cancelledOrderCount,
        Double completionRate,
        Double cancellationRate,
        long publishedProductCount,
        long saleListingCount,
        long wantedListingCount,
        long onSaleProductCount,
        long soldOutProductCount,
        long totalSaleQuantity,
        long totalSoldQuantity,
        Double inventorySellThroughRate,
        long approvedReportedProductCount,
        Double reportRate,
        Double disputeFreeRate,
        int trustScore,
        String profileLevel,
        String evidenceLevel,
        String summaryText,
        List<String> strengths,
        List<String> watchouts,
        boolean aiEnhanced,
        String aiModel
    ) {
    }

    public record UserProfile(
        Long userId,
        String username,
        String email,
        String phone,
        String role,
        LocalDateTime registerTime,
        Double rating,
        Long ratingCount,
        ReputationSummary reputation
    ) {
    }

    public record TradeSummary(
        Long userId,
        BigDecimal totalTradeAmount,
        long buyerOrderCount,
        long completedOrderCount,
        long sellerOrderCount,
        long publishedProductCount
    ) {
    }
}
