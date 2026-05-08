package com.campus.trade.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.SupportDtos;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.UserRepository;
import com.campus.trade.security.JwtService;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class SupportRealtimeServiceTest {

    @Mock
    private JwtService jwtService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private SupportRealtimeService supportRealtimeService;

    @Test
    void issueStreamTokenUsesDedicatedShortLivedToken() {
        UserInfo user = UserInfo.builder()
            .userId(88L)
            .username("user88")
            .role(StatusValues.ROLE_USER)
            .build();
        LocalDateTime expireTime = LocalDateTime.of(2026, 4, 20, 18, 0);

        when(jwtService.generateSupportStreamToken(user)).thenReturn("stream-token");
        when(jwtService.extractExpiration("stream-token")).thenReturn(expireTime);

        SupportDtos.SupportStreamToken response = supportRealtimeService.issueStreamToken(user);

        assertThat(response.token()).isEqualTo("stream-token");
        assertThat(response.expireTime()).isEqualTo(expireTime);
    }

    @Test
    void authenticateStreamTokenRejectsInvalidDedicatedToken() {
        UserInfo user = UserInfo.builder()
            .userId(89L)
            .username("user89")
            .role(StatusValues.ROLE_USER)
            .build();

        when(jwtService.extractUsername("bad-stream-token")).thenReturn(user.getUsername());
        when(userRepository.findByUsername(user.getUsername())).thenReturn(Optional.of(user));
        when(jwtService.isSupportStreamTokenValid("bad-stream-token", user)).thenReturn(false);

        assertThatThrownBy(() -> supportRealtimeService.authenticateStreamToken("bad-stream-token"))
            .isInstanceOf(ApiException.class)
            .satisfies(exception -> {
                ApiException apiException = (ApiException) exception;
                assertThat(apiException.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
            });
    }
}
