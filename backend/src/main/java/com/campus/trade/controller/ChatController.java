package com.campus.trade.controller;

import com.campus.trade.dto.ChatDtos;
import com.campus.trade.model.UserInfo;
import com.campus.trade.service.ChatService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @GetMapping("/conversations")
    public List<ChatDtos.ConversationSummary> conversations(@AuthenticationPrincipal UserInfo currentUser) {
        return chatService.listConversations(currentUser);
    }

    @GetMapping("/conversations/{conversationId}")
    public ChatDtos.ConversationDetail detail(@PathVariable Long conversationId,
                                              @AuthenticationPrincipal UserInfo currentUser) {
        return chatService.conversationDetail(conversationId, currentUser);
    }

    @PostMapping("/conversations/{conversationId}/messages")
    public ChatDtos.ConversationDetail sendMessage(@PathVariable Long conversationId,
                                                   @AuthenticationPrincipal UserInfo currentUser,
                                                   @Valid @RequestBody ChatDtos.ChatMessageCreateRequest request) {
        return chatService.sendMessage(conversationId, currentUser, request);
    }

    @PostMapping("/conversations/{conversationId}/offers")
    public ChatDtos.ConversationDetail createOffer(@PathVariable Long conversationId,
                                                   @AuthenticationPrincipal UserInfo currentUser,
                                                   @Valid @RequestBody ChatDtos.OfferCreateRequest request) {
        return chatService.createOffer(conversationId, currentUser, request);
    }

    @PutMapping("/messages/{messageId}/offer/accept")
    public ChatDtos.ConversationDetail acceptOffer(@PathVariable Long messageId,
                                                   @AuthenticationPrincipal UserInfo currentUser) {
        return chatService.acceptOffer(messageId, currentUser);
    }

    @PutMapping("/messages/{messageId}/offer/reject")
    public ChatDtos.ConversationDetail rejectOffer(@PathVariable Long messageId,
                                                   @AuthenticationPrincipal UserInfo currentUser) {
        return chatService.rejectOffer(messageId, currentUser);
    }

    @GetMapping("/product/{productId}")
    public ResponseEntity<ChatDtos.ConversationDetail> currentProductConversation(@PathVariable Long productId,
                                                                                  @AuthenticationPrincipal UserInfo currentUser) {
        return chatService.currentConversationByProduct(productId, currentUser)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/product/{productId}/contact")
    public ChatDtos.ConversationDetail contactSeller(@PathVariable Long productId,
                                                     @AuthenticationPrincipal UserInfo currentUser,
                                                     @Valid @RequestBody(required = false) ChatDtos.ContactSellerRequest request) {
        return chatService.contactSeller(productId, currentUser, request == null ? new ChatDtos.ContactSellerRequest() : request);
    }
}
