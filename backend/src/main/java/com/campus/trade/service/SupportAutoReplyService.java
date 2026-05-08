package com.campus.trade.service;

import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AiDtos;
import com.campus.trade.model.SupportConversation;
import com.campus.trade.model.SupportMessage;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.SupportConversationRepository;
import com.campus.trade.repository.SupportMessageRepository;
import com.campus.trade.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class SupportAutoReplyService {

    private static final Logger log = LoggerFactory.getLogger(SupportAutoReplyService.class);

    private static final String AUTO_REPLY_GOAL =
        "Reply directly to the user in the current support chat as AI customer support. "
            + "If the issue is complex or needs manual action, say that human support will continue following up.";

    private static final String FALLBACK_REPLY =
        "你好，这里是AI客服。我已经收到你的问题。请尽量补充订单号、商品名称、报错截图或操作步骤；如果涉及订单处理、举报或账号问题，我会继续转给人工客服跟进。";

    private final SupportMessageRepository supportMessageRepository;
    private final SupportConversationRepository supportConversationRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SupportAiReplyComposer supportAiReplyComposer;
    private final SupportRealtimeService supportRealtimeService;

    @Value("${app.ai.support.auto-reply-enabled:true}")
    private boolean autoReplyEnabled;

    @Value("${app.ai.support.agent-username:ai_support_bot}")
    private String agentUsername;

    @Value("${app.ai.support.agent-email:ai-support@campus.local}")
    private String agentEmail;

    @Transactional
    public void replyIfEligible(SupportConversation conversation, UserInfo sender) {
        if (!autoReplyEnabled || conversation == null || sender == null || isAdmin(sender)) {
            return;
        }
        if (!Boolean.TRUE.equals(conversation.getAiAssistantEnabled())) {
            return;
        }

        List<SupportMessage> messages = supportMessageRepository.findConversationMessages(conversation.getConversationId());
        if (messages.isEmpty()) {
            return;
        }

        SupportMessage latestMessage = messages.get(messages.size() - 1);
        if (!latestMessage.getSender().getUserId().equals(sender.getUserId())) {
            return;
        }

        UserInfo agent = resolveAgentUser();
        if (agent == null) {
            return;
        }

        String replyText = buildReplyText(conversation, messages);
        if (!StringUtils.hasText(replyText)) {
            return;
        }

        appendAutoReply(conversation, agent, replyText.trim());
    }

    private String buildReplyText(SupportConversation conversation, List<SupportMessage> messages) {
        try {
            SupportAiReplyComposer.SupportConversationSnapshot snapshot =
                supportAiReplyComposer.fromConversation(conversation, messages);
            AiDtos.SupportAssistantResponse response = supportAiReplyComposer.composeReply(snapshot, AUTO_REPLY_GOAL);
            String replyDraft = response.replyDraft();
            return StringUtils.hasText(replyDraft) ? truncate(replyDraft.trim(), 1000) : FALLBACK_REPLY;
        } catch (RuntimeException exception) {
            log.warn("AI support auto-reply failed for conversation {}", conversation.getConversationId(), exception);
            return FALLBACK_REPLY;
        }
    }

    private void appendAutoReply(SupportConversation conversation, UserInfo agent, String replyText) {
        LocalDateTime now = LocalDateTime.now();
        supportMessageRepository.save(SupportMessage.builder()
            .conversation(conversation)
            .sender(agent)
            .messageText(truncate(replyText, 1000))
            .createTime(now)
            .readByCounterparty(Boolean.FALSE)
            .build());

        conversation.setLastMessageTime(now);
        conversation.setLastMessagePreview(buildPreview(replyText));
        conversation.setLastSender(agent);
        conversation.setUserUnreadCount(safeCount(conversation.getUserUnreadCount()) + 1);
        supportConversationRepository.save(conversation);
        supportRealtimeService.publishConversationUpdated(conversation);
    }

    private UserInfo resolveAgentUser() {
        UserInfo existing = userRepository.findByUsername(agentUsername).orElse(null);
        if (existing != null) {
            if (!StatusValues.ROLE_ADMIN.equals(existing.getRole())) {
                log.warn("AI support agent user {} exists but is not an admin account", agentUsername);
                return null;
            }
            return existing;
        }

        return userRepository.save(UserInfo.builder()
            .username(agentUsername)
            .password(passwordEncoder.encode(UUID.randomUUID().toString()))
            .email(agentEmail)
            .role(StatusValues.ROLE_ADMIN)
            .build());
    }

    private boolean isAdmin(UserInfo user) {
        return user != null && StatusValues.ROLE_ADMIN.equals(user.getRole());
    }

    private int safeCount(Integer value) {
        return value == null ? 0 : value;
    }

    private String buildPreview(String messageText) {
        String normalized = messageText == null ? "" : messageText.trim();
        if (normalized.length() <= 80) {
            return normalized;
        }
        return normalized.substring(0, 80) + "...";
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
