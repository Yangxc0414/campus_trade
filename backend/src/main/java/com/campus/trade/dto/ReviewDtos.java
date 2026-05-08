package com.campus.trade.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import lombok.Data;

public final class ReviewDtos {

    private ReviewDtos() {
    }

    @Data
    public static class ReviewCreateRequest {
        @Min(value = 1, message = "评分最小为1")
        @Max(value = 5, message = "评分最大为5")
        private Integer rating;

        @Min(value = 1, message = "评分最小为1")
        @Max(value = 5, message = "评分最大为5")
        private Integer descriptionMatchScore;

        @Min(value = 1, message = "评分最小为1")
        @Max(value = 5, message = "评分最大为5")
        private Integer communicationScore;

        @Min(value = 1, message = "评分最小为1")
        @Max(value = 5, message = "评分最大为5")
        private Integer punctualityScore;

        @NotBlank(message = "评价内容不能为空")
        @Size(max = 500, message = "评价长度不能超过500")
        private String comment;
    }

    public record ReviewView(
        Long reviewId,
        Long userId,
        String username,
        Integer rating,
        Integer descriptionMatchScore,
        Integer communicationScore,
        Integer punctualityScore,
        String comment,
        LocalDateTime reviewTime
    ) {
    }
}
