package com.campus.trade.dto;

import java.time.LocalDateTime;

public final class SessionDtos {

    private SessionDtos() {
    }

    public record SessionView(
        Long sessionId,
        String status,
        LocalDateTime loginTime,
        LocalDateTime expireTime,
        LocalDateTime logoutTime,
        String revokeReason,
        String clientInfo,
        String ipAddress,
        boolean currentSession
    ) {
    }
}
