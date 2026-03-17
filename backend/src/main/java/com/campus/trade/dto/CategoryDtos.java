package com.campus.trade.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

public final class CategoryDtos {

    private CategoryDtos() {
    }

    @Data
    public static class CategoryForm {
        @NotBlank(message = "分类名称不能为空")
        @Size(max = 50, message = "分类名称长度不能超过50")
        private String categoryName;
    }

    public record CategoryView(Long categoryId, String categoryName) {
    }
}
