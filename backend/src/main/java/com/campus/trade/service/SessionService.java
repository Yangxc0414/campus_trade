package com.campus.trade.service;

import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.SessionDtos;
import com.campus.trade.model.UserInfo;
import com.campus.trade.model.UserSession;
import com.campus.trade.repository.UserSessionRepository;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SessionService {

    private final UserSessionRepository userSessionRepository;

    @Transactional
    public void createSession(UserInfo user,
                              String token,
                              LocalDateTime expireTime,
                              String clientInfo,
                              String ipAddress) {
        userSessionRepository.save(UserSession.builder()
            .user(user)
            .token(token)
            .expireTime(expireTime)
            .status(StatusValues.SESSION_ACTIVE)
            .clientInfo(limit(clientInfo, 500))
            .ipAddress(limit(ipAddress, 64))
            .build());
    }

    @Transactional
    public boolean isTokenActive(String token) {
        return userSessionRepository.findByToken(token)
            .map(session -> {
                if (!StatusValues.SESSION_ACTIVE.equals(session.getStatus())) {
                    return false;
                }
                if (session.getExpireTime().isBefore(LocalDateTime.now())) {
                    expireSession(session);
                    return false;
                }
                return true;
            })
            .orElse(false);
    }

    @Transactional
    public void revokeToken(String token, String reason) {
        userSessionRepository.findByToken(token).ifPresent(session -> revokeSession(session, reason));
    }

    @Transactional
    public void revokeAllSessions(Long userId, String reason) {
        userSessionRepository.findByUserUserIdOrderByLoginTimeDesc(userId)
            .forEach(session -> revokeSession(session, reason));
    }

    public List<SessionDtos.SessionView> userSessions(UserInfo currentUser, String currentToken) {
        return userSessionRepository.findByUserUserIdOrderByLoginTimeDesc(currentUser.getUserId())
            .stream()
            .map(session -> toView(session, currentToken))
            .toList();
    }

    private void expireSession(UserSession session) {
        session.setStatus(StatusValues.SESSION_EXPIRED);
        if (session.getLogoutTime() == null) {
            session.setLogoutTime(LocalDateTime.now());
        }
        if (!StringUtils.hasText(session.getRevokeReason())) {
            session.setRevokeReason("登录凭证已过期");
        }
        userSessionRepository.save(session);
    }

    private void revokeSession(UserSession session, String reason) {
        if (StatusValues.SESSION_REVOKED.equals(session.getStatus())) {
            return;
        }
        session.setStatus(StatusValues.SESSION_REVOKED);
        session.setLogoutTime(LocalDateTime.now());
        session.setRevokeReason(limit(reason, 200));
        userSessionRepository.save(session);
    }

    private SessionDtos.SessionView toView(UserSession session, String currentToken) {
        return new SessionDtos.SessionView(
            session.getSessionId(),
            session.getStatus(),
            session.getLoginTime(),
            session.getExpireTime(),
            session.getLogoutTime(),
            session.getRevokeReason(),
            session.getClientInfo(),
            session.getIpAddress(),
            session.getToken().equals(currentToken)
        );
    }

    private String limit(String value, int maxLength) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim();
        return normalized.length() <= maxLength ? normalized : normalized.substring(0, maxLength);
    }
}
