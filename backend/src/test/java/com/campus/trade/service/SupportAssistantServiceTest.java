package com.campus.trade.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AiDtos;
import com.campus.trade.dto.SupportDtos;
import com.campus.trade.model.UserInfo;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class SupportAssistantServiceTest {

    @Mock
    private SupportService supportService;

    @Mock
    private SupportAiReplyComposer supportAiReplyComposer;

    private SupportAssistantService supportAssistantService;

    @BeforeEach
    void setUp() {
        supportAssistantService = new SupportAssistantService(supportService, supportAiReplyComposer);
    }

    @Test
    void generateReplyDraftRejectsNormalUser() {
        UserInfo user = UserInfo.builder()
            .userId(2L)
            .username("student")
            .role(StatusValues.ROLE_USER)
            .build();
        AiDtos.SupportAssistantRequest request = new AiDtos.SupportAssistantRequest();
        request.setConversationId(12L);

        assertThatThrownBy(() -> supportAssistantService.generateReplyDraft(user, request))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException apiException = (ApiException) error;
                assertThat(apiException.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                assertThat(apiException.getMessage()).contains("仅管理员");
            });
    }

    @Test
    void generateReplyDraftUsesConversationComposer() {
        UserInfo admin = UserInfo.builder()
            .userId(1L)
            .username("admin")
            .role(StatusValues.ROLE_ADMIN)
            .build();
        AiDtos.SupportAssistantRequest request = new AiDtos.SupportAssistantRequest();
        request.setConversationId(12L);
        request.setReplyGoal("Ask for the order number first");

        SupportDtos.ConversationDetail detail = new SupportDtos.ConversationDetail(
            new SupportDtos.ConversationSummary(
                12L,
                2L,
                "student",
                StatusValues.ROLE_USER,
                LocalDateTime.now().minusHours(2),
                LocalDateTime.now().minusMinutes(5),
                "Order status still pending",
                2L,
                "student",
                StatusValues.ROLE_USER,
                1,
                true
            ),
            List.of(
                new SupportDtos.SupportMessageView(
                    101L,
                    "I paid but the order status still looks wrong.",
                    LocalDateTime.now().minusMinutes(20),
                    2L,
                    "student",
                    StatusValues.ROLE_USER,
                    false,
                    false,
                    null
                )
            )
        );

        AiDtos.SupportAssistantResponse composed = new AiDtos.SupportAssistantResponse(
            "订单状态未同步",
            "你好，我已经收到你的问题。请先补充订单号和支付截图，我会继续帮你核对。",
            List.of("订单号", "支付截图"),
            List.of("涉及订单状态核对"),
            true,
            "high",
            "deepseek-chat"
        );

        SupportAiReplyComposer.SupportConversationSnapshot snapshot =
            new SupportAiReplyComposer.SupportConversationSnapshot(
                12L,
                2L,
                "student",
                StatusValues.ROLE_USER,
                detail.conversation().createTime(),
                detail.conversation().lastMessageTime(),
                List.of()
            );

        when(supportService.conversationDetail(request.getConversationId(), admin)).thenReturn(detail);
        when(supportAiReplyComposer.fromConversationDetail(detail)).thenReturn(snapshot);
        when(supportAiReplyComposer.composeReply(snapshot, request.getReplyGoal())).thenReturn(composed);

        AiDtos.SupportAssistantResponse response = supportAssistantService.generateReplyDraft(admin, request);

        assertThat(response).isEqualTo(composed);
        verify(supportService).conversationDetail(request.getConversationId(), admin);
        verify(supportAiReplyComposer).fromConversationDetail(detail);
        verify(supportAiReplyComposer).composeReply(snapshot, request.getReplyGoal());
    }
}
