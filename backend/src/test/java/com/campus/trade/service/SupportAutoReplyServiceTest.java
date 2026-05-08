package com.campus.trade.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class SupportAutoReplyServiceTest {

    @Mock
    private SupportMessageRepository supportMessageRepository;

    @Mock
    private SupportConversationRepository supportConversationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    @Mock
    private SupportAiReplyComposer supportAiReplyComposer;

    @Mock
    private SupportRealtimeService supportRealtimeService;

    private SupportAutoReplyService supportAutoReplyService;

    @BeforeEach
    void setUp() {
        supportAutoReplyService = new SupportAutoReplyService(
            supportMessageRepository,
            supportConversationRepository,
            userRepository,
            passwordEncoder,
            supportAiReplyComposer,
            supportRealtimeService
        );
        ReflectionTestUtils.setField(supportAutoReplyService, "autoReplyEnabled", true);
        ReflectionTestUtils.setField(supportAutoReplyService, "agentUsername", "ai_support_bot");
        ReflectionTestUtils.setField(supportAutoReplyService, "agentEmail", "ai-support@campus.local");
    }

    @Test
    void replyIfEligibleAppendsAiSupportMessageAndPreservesAdminUnreadCount() {
        UserInfo student = UserInfo.builder()
            .userId(2L)
            .username("student")
            .role(StatusValues.ROLE_USER)
            .build();
        UserInfo aiAgent = UserInfo.builder()
            .userId(3L)
            .username("ai_support_bot")
            .role(StatusValues.ROLE_ADMIN)
            .build();
        SupportConversation conversation = SupportConversation.builder()
            .conversationId(88L)
            .user(student)
            .createTime(LocalDateTime.now().minusMinutes(10))
            .lastMessageTime(LocalDateTime.now().minusMinutes(1))
            .adminUnreadCount(1)
            .userUnreadCount(0)
            .aiAssistantEnabled(Boolean.TRUE)
            .build();
        SupportMessage latestUserMessage = SupportMessage.builder()
            .messageId(501L)
            .conversation(conversation)
            .sender(student)
            .messageText("My paid order still shows pending.")
            .createTime(LocalDateTime.now().minusMinutes(1))
            .readByCounterparty(Boolean.FALSE)
            .build();
        SupportAiReplyComposer.SupportConversationSnapshot snapshot =
            new SupportAiReplyComposer.SupportConversationSnapshot(
                88L,
                2L,
                "student",
                StatusValues.ROLE_USER,
                conversation.getCreateTime(),
                conversation.getLastMessageTime(),
                List.of()
            );
        AiDtos.SupportAssistantResponse aiResponse = new AiDtos.SupportAssistantResponse(
            "订单状态问题",
            "你好，我已经收到你的问题。请补充订单号和支付截图，我会继续帮你核对。",
            List.of("订单号", "支付截图"),
            List.of("涉及订单状态核对"),
            true,
            "high",
            "deepseek-chat"
        );

        when(supportMessageRepository.findConversationMessages(conversation.getConversationId()))
            .thenReturn(List.of(latestUserMessage));
        when(userRepository.findByUsername("ai_support_bot")).thenReturn(Optional.of(aiAgent));
        when(supportAiReplyComposer.fromConversation(conversation, List.of(latestUserMessage))).thenReturn(snapshot);
        when(supportAiReplyComposer.composeReply(eq(snapshot), anyString()))
            .thenReturn(aiResponse);

        supportAutoReplyService.replyIfEligible(conversation, student);

        ArgumentCaptor<SupportMessage> messageCaptor = ArgumentCaptor.forClass(SupportMessage.class);
        verify(supportMessageRepository).save(messageCaptor.capture());
        verify(supportConversationRepository).save(conversation);

        SupportMessage savedMessage = messageCaptor.getValue();
        assertThat(savedMessage.getSender()).isEqualTo(aiAgent);
        assertThat(savedMessage.getMessageText()).contains("订单号");
        assertThat(conversation.getLastSender()).isEqualTo(aiAgent);
        assertThat(conversation.getAdminUnreadCount()).isEqualTo(1);
        assertThat(conversation.getUserUnreadCount()).isEqualTo(1);
    }

    @Test
    void replyIfEligibleFallsBackWhenComposerFails() {
        UserInfo student = UserInfo.builder()
            .userId(2L)
            .username("student")
            .role(StatusValues.ROLE_USER)
            .build();
        UserInfo aiAgent = UserInfo.builder()
            .userId(3L)
            .username("ai_support_bot")
            .role(StatusValues.ROLE_ADMIN)
            .build();
        SupportConversation conversation = SupportConversation.builder()
            .conversationId(90L)
            .user(student)
            .createTime(LocalDateTime.now().minusMinutes(10))
            .lastMessageTime(LocalDateTime.now().minusMinutes(1))
            .adminUnreadCount(2)
            .userUnreadCount(0)
            .aiAssistantEnabled(Boolean.TRUE)
            .build();
        SupportMessage latestUserMessage = SupportMessage.builder()
            .messageId(601L)
            .conversation(conversation)
            .sender(student)
            .messageText("I cannot find the report entry.")
            .createTime(LocalDateTime.now().minusMinutes(1))
            .readByCounterparty(Boolean.FALSE)
            .build();

        when(supportMessageRepository.findConversationMessages(conversation.getConversationId()))
            .thenReturn(List.of(latestUserMessage));
        when(userRepository.findByUsername("ai_support_bot")).thenReturn(Optional.of(aiAgent));
        when(supportAiReplyComposer.fromConversation(conversation, List.of(latestUserMessage)))
            .thenThrow(new RuntimeException("DeepSeek timeout"));

        supportAutoReplyService.replyIfEligible(conversation, student);

        ArgumentCaptor<SupportMessage> messageCaptor = ArgumentCaptor.forClass(SupportMessage.class);
        verify(supportMessageRepository).save(messageCaptor.capture());
        assertThat(messageCaptor.getValue().getMessageText()).contains("AI客服");
        assertThat(conversation.getAdminUnreadCount()).isEqualTo(2);
    }
}
