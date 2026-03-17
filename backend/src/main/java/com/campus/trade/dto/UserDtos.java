package com.campus.trade.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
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

    public record UserProfile(
        Long userId,
        String username,
        String email,
        String phone,
        String role,
        LocalDateTime registerTime,
        Double rating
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
