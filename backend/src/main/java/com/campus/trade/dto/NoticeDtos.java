package com.campus.trade.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import lombok.Data;

public final class NoticeDtos {

    private NoticeDtos() {
    }

    @Data
    public static class NoticeForm {
        @NotBlank(message = "公告标题不能为空")
        @Size(max = 100, message = "公告标题长度不能超过100")
        private String title;

        @NotBlank(message = "公告内容不能为空")
        @Size(max = 4000, message = "公告内容长度不能超过4000")
        private String content;

        @NotBlank(message = "公告类型不能为空")
        private String noticeType;

        private Boolean active = Boolean.TRUE;

        private Boolean pinned = Boolean.FALSE;
    }

    public record NoticeView(
        Long noticeId,
        String title,
        String content,
        String noticeType,
        String noticeStatus,
        boolean pinned,
        LocalDateTime createdTime,
        LocalDateTime updatedTime,
        Long createdBy,
        String createdByName
    ) {
    }
}
