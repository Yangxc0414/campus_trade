package com.campus.trade.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.SupportDtos;
import com.campus.trade.model.SupportConversation;
import com.campus.trade.model.SupportMessage;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.SupportConversationRepository;
import com.campus.trade.repository.SupportMessageRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class SupportServiceTest {

    @Mock
    private SupportConversationRepository supportConversationRepository;

    @Mock
    private SupportMessageRepository supportMessageRepository;

    @Mock
    private SupportAutoReplyService supportAutoReplyService;

    @Mock
    private SupportRealtimeService supportRealtimeService;

    @InjectMocks
    private SupportService supportService;

    @Test
    void contactSupportCreatesConversationAndMarksAdminSideUnread() {
        UserInfo user = UserInfo.builder()
            .userId(8L)
            .username("student")
            .role(StatusValues.ROLE_USER)
            .build();
        SupportDtos.SupportMessageCreateRequest request = new SupportDtos.SupportMessageCreateRequest();
        request.setMessage("I need help with an order issue.");

        when(supportConversationRepository.findByUserUserId(user.getUserId()))
            .thenReturn(Optional.empty(), Optional.of(SupportConversation.builder()
                .conversationId(11L)
                .user(user)
                .adminUnreadCount(1)
                .userUnreadCount(0)
                .lastSender(user)
                .lastMessagePreview("I need help with an order issue.")
                .build()));
        when(supportConversationRepository.save(any(SupportConversation.class))).thenAnswer(invocation -> {
            SupportConversation conversation = invocation.getArgument(0);
            if (conversation.getConversationId() == null) {
                conversation.setConversationId(11L);
            }
            return conversation;
        });
        when(supportMessageRepository.save(any(SupportMessage.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(supportMessageRepository.findConversationMessages(11L)).thenAnswer(invocation -> List.of(SupportMessage.builder()
            .messageId(21L)
            .conversation(SupportConversation.builder().conversationId(11L).user(user).build())
            .sender(user)
            .messageText(request.getMessage())
            .readByCounterparty(Boolean.FALSE)
            .build()));

        SupportDtos.ConversationDetail detail = supportService.contactSupport(user, request);

        assertThat(detail.conversation().conversationId()).isEqualTo(11L);
        assertThat(detail.conversation().requesterName()).isEqualTo("student");
        assertThat(detail.conversation().unreadCount()).isZero();
        assertThat(detail.messages()).hasSize(1);
        assertThat(detail.messages().get(0).messageText()).isEqualTo("I need help with an order issue.");
    }

    @Test
    void contactSupportRejectsAdminUser() {
        UserInfo admin = UserInfo.builder()
            .userId(1L)
            .username("admin")
            .role(StatusValues.ROLE_ADMIN)
            .build();
        SupportDtos.SupportMessageCreateRequest request = new SupportDtos.SupportMessageCreateRequest();
        request.setMessage("Need help");

        assertThatThrownBy(() -> supportService.contactSupport(admin, request))
            .isInstanceOf(ApiException.class)
            .satisfies(exception -> {
                ApiException apiException = (ApiException) exception;
                assertThat(apiException.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                assertThat(apiException.getMessage()).contains("管理员");
            });
    }
}
