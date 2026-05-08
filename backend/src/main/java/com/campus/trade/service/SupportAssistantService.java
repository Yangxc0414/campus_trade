package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AiDtos;
import com.campus.trade.dto.SupportDtos;
import com.campus.trade.model.UserInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SupportAssistantService {

    private final SupportService supportService;
    private final SupportAiReplyComposer supportAiReplyComposer;

    public AiDtos.SupportAssistantResponse generateReplyDraft(UserInfo currentUser, AiDtos.SupportAssistantRequest request) {
        ensureAdmin(currentUser);
        SupportDtos.ConversationDetail detail = supportService.conversationDetail(request.getConversationId(), currentUser);
        return supportAiReplyComposer.composeReply(
            supportAiReplyComposer.fromConversationDetail(detail),
            request.getReplyGoal()
        );
    }

    private void ensureAdmin(UserInfo currentUser) {
        if (currentUser == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "请先登录后再使用客服助手");
        }
        if (!StatusValues.ROLE_ADMIN.equals(currentUser.getRole())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "仅管理员可以使用客服助手");
        }
    }
}
