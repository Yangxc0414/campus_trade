package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AiDtos;
import com.campus.trade.model.AgentDeskMessage;
import com.campus.trade.model.AgentDeskSession;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.AgentDeskMessageRepository;
import com.campus.trade.repository.AgentDeskSessionRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AgentDeskSessionService {

    private static final int MAX_TITLE_LENGTH = 120;
    private static final int MAX_PREVIEW_LENGTH = 200;

    private final AgentDeskSessionRepository agentDeskSessionRepository;
    private final AgentDeskMessageRepository agentDeskMessageRepository;
    private final ObjectMapper objectMapper;

    public List<AiDtos.AgentDeskSessionSummary> listSessions(UserInfo currentUser) {
        ensureAdmin(currentUser);
        return agentDeskSessionRepository.findByOwnerUserIdOrderByLastMessageTimeDescSessionIdDesc(currentUser.getUserId()).stream()
            .map(this::toSummary)
            .toList();
    }

    public AiDtos.AgentDeskSessionDetail sessionDetail(Long sessionId, UserInfo currentUser) {
        ensureAdmin(currentUser);
        AgentDeskSession session = requireSession(sessionId, currentUser);
        List<AgentDeskMessage> messages = agentDeskMessageRepository.findSessionMessages(sessionId);
        AiDtos.AgentDeskChatResponse latestSnapshot = null;
        List<AiDtos.AgentDeskMessageView> items = messages.stream()
            .map(this::toMessageView)
            .toList();
        for (int index = items.size() - 1; index >= 0; index -= 1) {
            AiDtos.AgentDeskChatResponse payload = items.get(index).payload();
            if (payload != null) {
                latestSnapshot = payload;
                break;
            }
        }
        return new AiDtos.AgentDeskSessionDetail(toSummary(session), items, latestSnapshot);
    }

    @Transactional
    public AgentDeskSession createSession(UserInfo currentUser, String title) {
        ensureAdmin(currentUser);
        LocalDateTime now = LocalDateTime.now();
        return agentDeskSessionRepository.save(AgentDeskSession.builder()
            .owner(currentUser)
            .title(truncate(defaultTitle(title), MAX_TITLE_LENGTH))
            .createTime(now)
            .lastMessageTime(now)
            .lastMessagePreview("新会话已创建")
            .messageCount(0)
            .build());
    }

    @Transactional
    public void appendUserMessage(AgentDeskSession session, UserInfo currentUser, String messageText, LocalDateTime createTime) {
        ensureAdmin(currentUser);
        saveMessage(session, currentUser, "USER", messageText, null, null, createTime);
    }

    @Transactional
    public void appendAssistantMessage(AgentDeskSession session,
                                       AiDtos.AgentDeskChatResponse response,
                                       LocalDateTime createTime) {
        saveMessage(session, null, "ASSISTANT", response.reply(), response.intent(), serializePayload(response), createTime);
    }

    @Transactional
    public AiDtos.AgentDeskMessageView appendSystemNote(Long sessionId, UserInfo currentUser, String messageText) {
        ensureAdmin(currentUser);
        AgentDeskSession session = requireSession(sessionId, currentUser);
        AgentDeskMessage message = saveMessage(session, currentUser, "SYSTEM", messageText, "EXECUTION_NOTE", null, LocalDateTime.now());
        return toMessageView(message);
    }

    public AgentDeskSession requireSession(Long sessionId, UserInfo currentUser) {
        ensureAdmin(currentUser);
        return agentDeskSessionRepository.findBySessionIdAndOwnerUserId(sessionId, currentUser.getUserId())
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Agent Desk 会话不存在"));
    }

    public AiDtos.AgentDeskSessionSummary toSummary(AgentDeskSession session) {
        return new AiDtos.AgentDeskSessionSummary(
            session.getSessionId(),
            displayTitle(session),
            session.getCreateTime(),
            session.getLastMessageTime(),
            displayPreview(session),
            session.getLastMessageRole(),
            safeCount(session.getMessageCount())
        );
    }

    private AgentDeskMessage saveMessage(AgentDeskSession session,
                                         UserInfo sender,
                                         String role,
                                         String messageText,
                                         String intent,
                                         String payloadJson,
                                         LocalDateTime createTime) {
        LocalDateTime timestamp = createTime == null ? LocalDateTime.now() : createTime;
        AgentDeskMessage message = agentDeskMessageRepository.save(AgentDeskMessage.builder()
            .session(session)
            .sender(sender)
            .messageRole(role)
            .messageText(truncate(defaultMessage(messageText), 2000))
            .messageIntent(intent)
            .payloadJson(payloadJson)
            .createTime(timestamp)
            .build());

        session.setLastMessageTime(timestamp);
        session.setLastMessagePreview(buildPreview(messageText));
        session.setLastMessageRole(role);
        session.setMessageCount(safeCount(session.getMessageCount()) + 1);
        agentDeskSessionRepository.save(session);
        return message;
    }

    private AiDtos.AgentDeskMessageView toMessageView(AgentDeskMessage message) {
        AiDtos.AgentDeskChatResponse payload = deserializePayload(message.getPayloadJson());
        return new AiDtos.AgentDeskMessageView(
            message.getMessageId(),
            message.getSession().getSessionId(),
            message.getMessageRole(),
            message.getMessageText(),
            message.getMessageIntent(),
            message.getCreateTime(),
            payload
        );
    }

    private AiDtos.AgentDeskChatResponse deserializePayload(String payloadJson) {
        if (!StringUtils.hasText(payloadJson)) {
            return null;
        }
        try {
            return objectMapper.copy()
                .findAndRegisterModules()
                .readValue(payloadJson, AiDtos.AgentDeskChatResponse.class);
        } catch (JsonProcessingException exception) {
            log.warn("Failed to deserialize Agent Desk payload", exception);
            return null;
        }
    }

    private String serializePayload(AiDtos.AgentDeskChatResponse response) {
        try {
            return objectMapper.copy()
                .findAndRegisterModules()
                .writeValueAsString(response);
        } catch (JsonProcessingException exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Agent Desk 结果持久化失败");
        }
    }

    private void ensureAdmin(UserInfo currentUser) {
        if (currentUser == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "请先登录后再使用 Agent Desk");
        }
        if (!StatusValues.ROLE_ADMIN.equals(currentUser.getRole())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "仅管理员可以使用 Agent Desk");
        }
    }

    private int safeCount(Integer value) {
        return value == null ? 0 : value;
    }

    private String buildPreview(String messageText) {
        return truncate(defaultMessage(messageText), MAX_PREVIEW_LENGTH);
    }

    private String defaultMessage(String messageText) {
        return StringUtils.hasText(messageText) ? messageText.trim() : "空消息";
    }

    private String defaultTitle(String title) {
        return StringUtils.hasText(title) ? title.trim() : "新会话";
    }

    private String displayTitle(AgentDeskSession session) {
        String title = session.getTitle();
        if (!StringUtils.hasText(title) || isProbablyCorruptedText(title)) {
            return "Agent 会话 #" + session.getSessionId();
        }
        return title;
    }

    private String displayPreview(AgentDeskSession session) {
        String preview = session.getLastMessagePreview();
        if (!StringUtils.hasText(preview) || isProbablyCorruptedText(preview)) {
            return "等待第一条消息";
        }
        return preview;
    }

    private boolean isProbablyCorruptedText(String value) {
        if (!StringUtils.hasText(value)) {
            return false;
        }

        String text = value.trim();
        long questionCount = text.chars().filter(character -> character == '?').count();
        if (text.contains("\uFFFD") || text.contains("锟")) {
            return true;
        }
        if (questionCount >= 4 || (double) questionCount / Math.max(text.length(), 1) > 0.28D) {
            return true;
        }
        return text.contains("鐜板湪")
            || text.contains("鍟嗗搧")
            || text.contains("涓炬姤")
            || text.contains("瀹℃牳")
            || text.contains("浼氳瘽")
            || text.contains("鏉冮檺");
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength) + "...";
    }
}
