package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import java.time.LocalDateTime;
import org.springframework.http.HttpStatus;

final class TimeRangeFilterSupport {

    private TimeRangeFilterSupport() {
    }

    static void validate(LocalDateTime startTime, LocalDateTime endTime) {
        if (startTime != null && endTime != null && startTime.isAfter(endTime)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "开始时间不能晚于结束时间");
        }
    }

    static boolean contains(LocalDateTime value, LocalDateTime startTime, LocalDateTime endTime) {
        if (value == null) {
            return false;
        }
        if (startTime != null && value.isBefore(startTime)) {
            return false;
        }
        return endTime == null || !value.isAfter(endTime);
    }
}
