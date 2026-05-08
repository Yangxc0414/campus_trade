package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.SupportDtos;
import com.campus.trade.model.SupportConversation;
import com.campus.trade.model.SupportMessage;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.SupportConversationRepository;
import com.campus.trade.repository.SupportMessageRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SupportService {

    private static final String INITIAL_PREVIEW = "已创建客服会话";

    private final SupportConversationRepository supportConversationRepository;
    private final SupportMessageRepository supportMessageRepository;
    private final SupportAutoReplyService supportAutoReplyService;
    private final SupportRealtimeService supportRealtimeService;

    public List<SupportDtos.ConversationSummary> listConversations(UserInfo currentUser) {
        ensureAuthenticated(currentUser);
        return accessibleConversations(currentUser).stream()
            .map(conversation -> toSummary(conversation, currentUser))
            .toList();
    }

    public SupportDtos.UnreadCount unreadCount(UserInfo currentUser) {
        ensureAuthenticated(currentUser);
        long unreadCount = accessibleConversations(currentUser).stream()
            .mapToLong(conversation -> currentUnreadCount(conversation, currentUser))
            .sum();
        return new SupportDtos.UnreadCount(unreadCount);
    }

    @Transactional
    public SupportDtos.ConversationDetail contactSupport(UserInfo currentUser, SupportDtos.SupportMessageCreateRequest request) {
        ensureSupportUser(currentUser);
        SupportConversation conversation = supportConversationRepository.findByUserUserId(currentUser.getUserId())
            .orElseGet(() -> createConversation(currentUser, request.getAiAssistantEnabled()));
        applyAiAssistantPreference(conversation, request.getAiAssistantEnabled());
        appendTextMessage(conversation, currentUser, request.getMessage().trim());
        supportRealtimeService.publishConversationUpdated(conversation);
        supportAutoReplyService.replyIfEligible(conversation, currentUser);
        return loadConversationDetail(conversation, currentUser);
    }

    @Transactional
    public SupportDtos.ConversationDetail conversationDetail(Long conversationId, UserInfo currentUser) {
        ensureAuthenticated(currentUser);
        SupportConversation conversation = requireConversation(conversationId, currentUser);
        return loadConversationDetail(conversation, currentUser);
    }

    @Transactional
    public SupportDtos.ConversationDetail sendMessage(Long conversationId,
                                                      UserInfo currentUser,
                                                      SupportDtos.SupportMessageCreateRequest request) {
        ensureAuthenticated(currentUser);
        SupportConversation conversation = requireConversation(conversationId, currentUser);
        appendTextMessage(conversation, currentUser, request.getMessage().trim());
        supportRealtimeService.publishConversationUpdated(conversation);
        supportAutoReplyService.replyIfEligible(conversation, currentUser);
        return loadConversationDetail(conversation, currentUser);
    }

    @Transactional
    public SupportDtos.ConversationDetail updateAiAssistantPreference(Long conversationId,
                                                                     UserInfo currentUser,
                                                                     SupportDtos.SupportConversationPreferenceRequest request) {
        ensureSupportUser(currentUser);
        SupportConversation conversation = requireConversation(conversationId, currentUser);
        applyAiAssistantPreference(conversation, request.getAiAssistantEnabled());
        supportConversationRepository.save(conversation);
        supportRealtimeService.publishConversationUpdated(conversation);
        return loadConversationDetail(conversation, currentUser);
    }

    protected List<SupportConversation> accessibleConversations(UserInfo currentUser) {
        if (isAdmin(currentUser)) {
            return supportConversationRepository.findAllByOrderByLastMessageTimeDescConversationIdDesc();
        }
        return supportConversationRepository.findByUserUserIdOrderByLastMessageTimeDescConversationIdDesc(currentUser.getUserId());
    }

    @Transactional
    protected SupportConversation createConversation(UserInfo currentUser, Boolean aiAssistantEnabled) {
        try {
            LocalDateTime now = LocalDateTime.now();
            return supportConversationRepository.save(SupportConversation.builder()
                .user(currentUser)
                .createTime(now)
                .lastMessageTime(now)
                .lastMessagePreview(INITIAL_PREVIEW)
                .userUnreadCount(0)
                .adminUnreadCount(0)
                .aiAssistantEnabled(normalizeAiAssistantEnabled(aiAssistantEnabled))
                .build());
        } catch (DataIntegrityViolationException exception) {
            return supportConversationRepository.findByUserUserId(currentUser.getUserId())
                .orElseThrow(() -> exception);
        }
    }

    private SupportDtos.ConversationDetail loadConversationDetail(SupportConversation conversation, UserInfo currentUser) {
        List<SupportMessage> messages = supportMessageRepository.findConversationMessages(conversation.getConversationId());
        markConversationRead(conversation, currentUser, messages);
        return new SupportDtos.ConversationDetail(
            toSummary(conversation, currentUser),
            messages.stream().map(message -> toMessageView(message, currentUser)).toList()
        );
    }

    private void appendTextMessage(SupportConversation conversation, UserInfo sender, String messageText) {
        LocalDateTime now = LocalDateTime.now();
        SupportMessage message = SupportMessage.builder()
            .conversation(conversation)
            .sender(sender)
            .messageText(messageText)
            .createTime(now)
            .readByCounterparty(Boolean.FALSE)
            .build();

        updateConversationOnNewMessage(conversation, sender, messageText, now);
        supportMessageRepository.save(message);
        supportConversationRepository.save(conversation);
    }

    private void updateConversationOnNewMessage(SupportConversation conversation,
                                                UserInfo sender,
                                                String messageText,
                                                LocalDateTime now) {
        conversation.setLastMessageTime(now);
        conversation.setLastMessagePreview(buildPreview(messageText));
        conversation.setLastSender(sender);

        if (isAdmin(sender)) {
            conversation.setAdminUnreadCount(0);
            conversation.setUserUnreadCount(safeCount(conversation.getUserUnreadCount()) + 1);
            return;
        }

        conversation.setUserUnreadCount(0);
        conversation.setAdminUnreadCount(safeCount(conversation.getAdminUnreadCount()) + 1);
    }

    private void markConversationRead(SupportConversation conversation,
                                      UserInfo currentUser,
                                      List<SupportMessage> messages) {
        boolean currentIsAdmin = isAdmin(currentUser);
        boolean conversationChanged = false;
        List<SupportMessage> updatedMessages = new ArrayList<>();
        LocalDateTime readTime = null;

        for (SupportMessage message : messages) {
            if (isMessageFromCurrentSide(message, currentUser) || Boolean.TRUE.equals(message.getReadByCounterparty())) {
                continue;
            }
            if (readTime == null) {
                readTime = LocalDateTime.now();
            }
            message.setReadByCounterparty(Boolean.TRUE);
            message.setReadTime(readTime);
            updatedMessages.add(message);
        }

        if (currentIsAdmin) {
            if (safeCount(conversation.getAdminUnreadCount()) > 0) {
                conversation.setAdminUnreadCount(0);
                conversationChanged = true;
            }
        } else if (safeCount(conversation.getUserUnreadCount()) > 0) {
            conversation.setUserUnreadCount(0);
            conversationChanged = true;
        }

        if (!updatedMessages.isEmpty()) {
            supportMessageRepository.saveAll(updatedMessages);
        }
        if (conversationChanged) {
            supportConversationRepository.save(conversation);
        }
        if (!updatedMessages.isEmpty() || conversationChanged) {
            supportRealtimeService.publishConversationUpdated(conversation);
        }
    }

    private SupportConversation requireConversation(Long conversationId, UserInfo currentUser) {
        SupportConversation conversation = supportConversationRepository.findByConversationId(conversationId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "客服会话不存在"));
        if (!canAccessConversation(conversation, currentUser)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "客服会话不存在或无权查看");
        }
        return conversation;
    }

    private boolean canAccessConversation(SupportConversation conversation, UserInfo currentUser) {
        return conversation.getUser().getUserId().equals(currentUser.getUserId()) || isAdmin(currentUser);
    }

    private SupportDtos.ConversationSummary toSummary(SupportConversation conversation, UserInfo currentUser) {
        UserInfo lastSender = conversation.getLastSender();
        return new SupportDtos.ConversationSummary(
            conversation.getConversationId(),
            conversation.getUser().getUserId(),
            conversation.getUser().getUsername(),
            conversation.getUser().getRole(),
            conversation.getCreateTime(),
            conversation.getLastMessageTime(),
            conversation.getLastMessagePreview(),
            lastSender == null ? null : lastSender.getUserId(),
            lastSender == null ? null : lastSender.getUsername(),
            lastSender == null ? null : lastSender.getRole(),
            currentUnreadCount(conversation, currentUser),
            normalizeAiAssistantEnabled(conversation.getAiAssistantEnabled())
        );
    }

    private SupportDtos.SupportMessageView toMessageView(SupportMessage message, UserInfo currentUser) {
        return new SupportDtos.SupportMessageView(
            message.getMessageId(),
            message.getMessageText(),
            message.getCreateTime(),
            message.getSender().getUserId(),
            message.getSender().getUsername(),
            message.getSender().getRole(),
            message.getSender().getUserId().equals(currentUser.getUserId()),
            Boolean.TRUE.equals(message.getReadByCounterparty()),
            message.getReadTime()
        );
    }

    private int currentUnreadCount(SupportConversation conversation, UserInfo currentUser) {
        return isAdmin(currentUser)
            ? safeCount(conversation.getAdminUnreadCount())
            : safeCount(conversation.getUserUnreadCount());
    }

    private boolean isMessageFromCurrentSide(SupportMessage message, UserInfo currentUser) {
        if (isAdmin(currentUser)) {
            return isAdmin(message.getSender());
        }
        return message.getSender().getUserId().equals(currentUser.getUserId());
    }

    private void ensureAuthenticated(UserInfo currentUser) {
        if (currentUser == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "请先登录");
        }
    }

    private void ensureSupportUser(UserInfo currentUser) {
        ensureAuthenticated(currentUser);
        if (isAdmin(currentUser)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "管理员账号请直接在客服会话列表处理用户反馈");
        }
    }

    private boolean isAdmin(UserInfo currentUser) {
        return currentUser != null && StatusValues.ROLE_ADMIN.equals(currentUser.getRole());
    }

    private void applyAiAssistantPreference(SupportConversation conversation, Boolean aiAssistantEnabled) {
        if (conversation == null || aiAssistantEnabled == null) {
            return;
        }
        conversation.setAiAssistantEnabled(normalizeAiAssistantEnabled(aiAssistantEnabled));
    }

    private int safeCount(Integer value) {
        return value == null ? 0 : value;
    }

    private boolean normalizeAiAssistantEnabled(Boolean aiAssistantEnabled) {
        return !Boolean.FALSE.equals(aiAssistantEnabled);
    }

    private String buildPreview(String messageText) {
        String normalized = messageText == null ? "" : messageText.trim();
        if (normalized.length() <= 80) {
            return normalized;
        }
        return normalized.substring(0, 80) + "...";
    }
}
