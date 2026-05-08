package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.SupportDtos;
import com.campus.trade.model.SupportConversation;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.UserRepository;
import com.campus.trade.security.JwtService;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
@RequiredArgsConstructor
public class SupportRealtimeService {

    private static final String ADMIN_CHANNEL = "support-admin";

    private final JwtService jwtService;
    private final UserRepository userRepository;

    private final Map<String, CopyOnWriteArrayList<SseEmitter>> emittersByChannel = new ConcurrentHashMap<>();

    public SupportDtos.SupportStreamToken issueStreamToken(UserInfo currentUser) {
        if (currentUser == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "璇峰厛鐧诲綍");
        }

        String token = jwtService.generateSupportStreamToken(currentUser);
        return new SupportDtos.SupportStreamToken(token, jwtService.extractExpiration(token));
    }

    public UserInfo authenticateStreamToken(String token) {
        if (!StringUtils.hasText(token)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "请先登录");
        }

        String normalizedToken = token.trim();
        String username;
        try {
            username = jwtService.extractUsername(normalizedToken);
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "登录状态已失效，请重新登录");
        }

        UserInfo user = userRepository.findByUsername(username)
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "用户不存在"));
        if (!jwtService.isSupportStreamTokenValid(normalizedToken, user)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "登录状态已失效，请重新登录");
        }
        return user;
    }

    public SseEmitter subscribe(UserInfo currentUser) {
        SseEmitter emitter = new SseEmitter(0L);
        List<String> channels = channelsFor(currentUser);
        channels.forEach(channel -> emittersByChannel
            .computeIfAbsent(channel, ignored -> new CopyOnWriteArrayList<>())
            .add(emitter));

        emitter.onCompletion(() -> removeEmitter(channels, emitter));
        emitter.onTimeout(() -> removeEmitter(channels, emitter));
        emitter.onError(error -> removeEmitter(channels, emitter));

        try {
            emitter.send(SseEmitter.event()
                .name("support-connected")
                .data(Map.of(
                    "connected", true,
                    "serverTime", LocalDateTime.now().toString()
                )));
        } catch (IOException ex) {
            removeEmitter(channels, emitter);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "客服实时连接建立失败");
        }

        return emitter;
    }

    public void publishConversationUpdated(SupportConversation conversation) {
        if (conversation == null || conversation.getConversationId() == null || conversation.getUser() == null) {
            return;
        }

        SupportDtos.SupportStreamEvent payload = new SupportDtos.SupportStreamEvent(
            "conversation-updated",
            conversation.getConversationId(),
            conversation.getLastMessageTime()
        );

        sendToChannel(channelForUser(conversation.getUser().getUserId()), payload);
        sendToChannel(ADMIN_CHANNEL, payload);
    }

    private void sendToChannel(String channel, SupportDtos.SupportStreamEvent payload) {
        CopyOnWriteArrayList<SseEmitter> emitters = emittersByChannel.get(channel);
        if (emitters == null || emitters.isEmpty()) {
            return;
        }

        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event()
                    .name("support-conversation-updated")
                    .data(payload));
            } catch (IOException ex) {
                emitters.remove(emitter);
            }
        }

        if (emitters.isEmpty()) {
            emittersByChannel.remove(channel);
        }
    }

    private List<String> channelsFor(UserInfo currentUser) {
        if (currentUser != null && StatusValues.ROLE_ADMIN.equals(currentUser.getRole())) {
            return List.of(ADMIN_CHANNEL);
        }
        return List.of(channelForUser(currentUser.getUserId()));
    }

    private String channelForUser(Long userId) {
        return "support-user-" + userId;
    }

    private void removeEmitter(List<String> channels, SseEmitter emitter) {
        for (String channel : channels) {
            CopyOnWriteArrayList<SseEmitter> emitters = emittersByChannel.get(channel);
            if (emitters == null) {
                continue;
            }
            emitters.remove(emitter);
            if (emitters.isEmpty()) {
                emittersByChannel.remove(channel);
            }
        }
    }
}
