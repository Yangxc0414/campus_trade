package com.campus.trade.controller;

import com.campus.trade.dto.SupportDtos;
import com.campus.trade.model.UserInfo;
import com.campus.trade.service.SupportRealtimeService;
import com.campus.trade.service.SupportService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/support")
@RequiredArgsConstructor
public class SupportController {

    private final SupportService supportService;
    private final SupportRealtimeService supportRealtimeService;

    @GetMapping("/conversations")
    public List<SupportDtos.ConversationSummary> conversations(@AuthenticationPrincipal UserInfo currentUser) {
        return supportService.listConversations(currentUser);
    }

    @GetMapping("/conversations/{conversationId}")
    public SupportDtos.ConversationDetail conversationDetail(@PathVariable Long conversationId,
                                                             @AuthenticationPrincipal UserInfo currentUser) {
        return supportService.conversationDetail(conversationId, currentUser);
    }

    @PostMapping("/conversations")
    public SupportDtos.ConversationDetail contactSupport(@AuthenticationPrincipal UserInfo currentUser,
                                                         @Valid @RequestBody SupportDtos.SupportMessageCreateRequest request) {
        return supportService.contactSupport(currentUser, request);
    }

    @PostMapping("/conversations/{conversationId}/messages")
    public SupportDtos.ConversationDetail sendMessage(@PathVariable Long conversationId,
                                                      @AuthenticationPrincipal UserInfo currentUser,
                                                      @Valid @RequestBody SupportDtos.SupportMessageCreateRequest request) {
        return supportService.sendMessage(conversationId, currentUser, request);
    }

    @PutMapping("/conversations/{conversationId}/ai-preference")
    public SupportDtos.ConversationDetail updateAiPreference(@PathVariable Long conversationId,
                                                             @AuthenticationPrincipal UserInfo currentUser,
                                                             @Valid @RequestBody SupportDtos.SupportConversationPreferenceRequest request) {
        return supportService.updateAiAssistantPreference(conversationId, currentUser, request);
    }

    @GetMapping("/unread-count")
    public SupportDtos.UnreadCount unreadCount(@AuthenticationPrincipal UserInfo currentUser) {
        return supportService.unreadCount(currentUser);
    }

    @GetMapping("/stream-token")
    public SupportDtos.SupportStreamToken streamToken(@AuthenticationPrincipal UserInfo currentUser) {
        return supportRealtimeService.issueStreamToken(currentUser);
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestParam("token") String token) {
        UserInfo currentUser = supportRealtimeService.authenticateStreamToken(token);
        return supportRealtimeService.subscribe(currentUser);
    }
}
