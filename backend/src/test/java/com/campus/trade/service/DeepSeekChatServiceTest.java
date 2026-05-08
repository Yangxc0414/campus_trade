package com.campus.trade.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.campus.trade.common.ApiException;
import com.campus.trade.config.AiConfig.DeepSeekSettings;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class DeepSeekChatServiceTest {

    @Mock
    private HttpClient httpClient;

    @Mock
    private AiAgentAuditService aiAgentAuditService;

    @Mock
    private HttpResponse<String> httpResponse;

    private DeepSeekChatService deepSeekChatService;

    @BeforeEach
    void setUp() {
        DeepSeekSettings settings = new DeepSeekSettings(
            "test-key",
            "https://api.deepseek.com",
            "deepseek-chat",
            0.3d,
            900,
            8000,
            20000
        );
        deepSeekChatService = new DeepSeekChatService(
            httpClient,
            settings,
            new ObjectMapper(),
            aiAgentAuditService
        );
    }

    @Test
    void completeJsonRecordsSuccessAudit() throws Exception {
        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn("""
            {
              "model": "deepseek-chat",
              "choices": [
                {
                  "message": {
                    "role": "assistant",
                    "content": "{\\"summary\\":\\"ok\\"}"
                  },
                  "finish_reason": "stop"
                }
              ]
            }
            """);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(httpResponse);

        DeepSeekChatService.JsonCompletion<TestPayload> completion = deepSeekChatService.completeJson(
            "publish-assistant",
            "system prompt",
            "user prompt",
            TestPayload.class
        );

        assertThat(completion.payload().summary()).isEqualTo("ok");
        assertThat(completion.model()).isEqualTo("deepseek-chat");
        verify(aiAgentAuditService).recordSuccess(
            anyString(),
            eq("publish-assistant"),
            eq("deepseek-chat"),
            eq("deepseek-chat"),
            eq(1),
            anyLong(),
            eq("stop"),
            eq("system prompt"),
            eq("user prompt"),
            contains("\"summary\":\"ok\""),
            eq(TestPayload.class)
        );
    }

    @Test
    void completeJsonUsesFinishReasonLengthForInvalidJsonFailure() throws Exception {
        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn("""
            {
              "model": "deepseek-chat",
              "choices": [
                {
                  "message": {
                    "role": "assistant",
                    "content": "{\\"summary\\":\\"broken\\""
                  },
                  "finish_reason": "length"
                }
              ]
            }
            """);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(httpResponse);

        assertThatThrownBy(() -> deepSeekChatService.completeJson(
            "oracle-insight-assistant",
            "system prompt",
            "user prompt",
            TestPayload.class
        ))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException apiException = (ApiException) error;
                assertThat(apiException.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY);
                assertThat(apiException.getMessage()).contains("输出长度上限");
            });

        verify(aiAgentAuditService).recordFailure(
            anyString(),
            eq("INVALID_JSON"),
            eq("deepseek-chat"),
            eq("deepseek-chat"),
            eq(1),
            any(),
            eq("length"),
            eq("oracle-insight-assistant"),
            eq("system prompt"),
            eq("user prompt"),
            contains("\"summary\":\"broken\""),
            contains("finish_reason=length"),
            eq(TestPayload.class)
        );
    }

    @Test
    void completeJsonRetriesAfterIoFailureAndEventuallySucceeds() throws Exception {
        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn("""
            {
              "model": "deepseek-chat",
              "choices": [
                {
                  "message": {
                    "role": "assistant",
                    "content": "{\\"summary\\":\\"retry-ok\\"}"
                  },
                  "finish_reason": "stop"
                }
              ]
            }
            """);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
            .thenThrow(new IOException("request timed out"))
            .thenReturn(httpResponse);

        DeepSeekChatService.JsonCompletion<TestPayload> completion = deepSeekChatService.completeJson(
            "seller-insight-assistant",
            "system prompt",
            "user prompt",
            TestPayload.class
        );

        assertThat(completion.payload().summary()).isEqualTo("retry-ok");
        assertThat(completion.attempt()).isEqualTo(2);
        verify(aiAgentAuditService).recordFailure(
            anyString(),
            eq("FAILURE"),
            eq("deepseek-chat"),
            eq(null),
            eq(1),
            any(),
            eq(null),
            eq("seller-insight-assistant"),
            eq("system prompt"),
            eq("user prompt"),
            eq(null),
            contains("DeepSeek"),
            eq(TestPayload.class)
        );
        verify(aiAgentAuditService).recordSuccess(
            anyString(),
            eq("seller-insight-assistant"),
            eq("deepseek-chat"),
            eq("deepseek-chat"),
            eq(2),
            anyLong(),
            eq("stop"),
            eq("system prompt"),
            eq("user prompt"),
            contains("\"summary\":\"retry-ok\""),
            eq(TestPayload.class)
        );
    }

    private record TestPayload(String summary) {
    }
}
