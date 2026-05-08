package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.config.AiConfig.DeepSeekSettings;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@Slf4j
@RequiredArgsConstructor
public class DeepSeekChatService {

    private static final String DEFAULT_ASSISTANT_NAME = "unspecified-assistant";

    private final HttpClient deepSeekHttpClient;
    private final DeepSeekSettings settings;
    private final ObjectMapper objectMapper;
    private final AiAgentAuditService aiAgentAuditService;

    public <T> JsonCompletion<T> completeJson(String systemPrompt, String userPrompt, Class<T> responseType) {
        return completeJson(DEFAULT_ASSISTANT_NAME, systemPrompt, userPrompt, responseType);
    }

    public <T> JsonCompletion<T> completeJson(String assistantName,
                                              String systemPrompt,
                                              String userPrompt,
                                              Class<T> responseType) {
        String normalizedAssistantName = normalizeAssistantName(assistantName);
        String requestedModel = settings.model();
        String runId = UUID.randomUUID().toString();
        if (!StringUtils.hasText(settings.apiKey())) {
            log.warn(
                "AI assistant invocation blocked because DEEPSEEK_API_KEY is missing assistant={} runId={}",
                normalizedAssistantName,
                runId
            );
            aiAgentAuditService.recordFailure(
                runId,
                "CONFIG_BLOCKED",
                requestedModel,
                null,
                0,
                null,
                null,
                normalizedAssistantName,
                systemPrompt,
                userPrompt,
                null,
                "DEEPSEEK_API_KEY is missing",
                responseType
            );
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "DeepSeek API Key 未配置，请先设置 DEEPSEEK_API_KEY");
        }

        ChatCompletionRequest payload = new ChatCompletionRequest(
            requestedModel,
            List.of(
                new ChatMessage("system", systemPrompt),
                new ChatMessage("user", userPrompt)
            ),
            new ResponseFormat("json_object"),
            settings.temperature(),
            settings.maxTokens()
        );

        for (int attempt = 1; attempt <= 2; attempt++) {
            InvocationResult invocationResult;
            try {
                invocationResult = invoke(normalizedAssistantName, runId, attempt, payload);
            } catch (InvokeFailureException ex) {
                aiAgentAuditService.recordFailure(
                    runId,
                    "FAILURE",
                    requestedModel,
                    null,
                    attempt,
                    ex.durationMs(),
                    null,
                    normalizedAssistantName,
                    systemPrompt,
                    userPrompt,
                    ex.responseBody(),
                    ex.apiException().getMessage(),
                    responseType
                );
                if (attempt < 2) {
                    log.info(
                        "Retrying AI assistant after transient failure assistant={} runId={} nextAttempt={}",
                        normalizedAssistantName,
                        runId,
                        attempt + 1
                    );
                    continue;
                }
                throw ex.apiException();
            }

            ChatCompletionResponse response = invocationResult.response();
            String actualModel = resolveModel(response);
            String finishReason = extractFinishReason(response);
            String content = extractContent(response);
            if (!StringUtils.hasText(content)) {
                log.warn(
                    "AI assistant returned empty content assistant={} runId={} attempt={} finishReason={}",
                    normalizedAssistantName,
                    runId,
                    attempt,
                    finishReason
                );
                aiAgentAuditService.recordFailure(
                    runId,
                    "EMPTY_RESPONSE",
                    requestedModel,
                    actualModel,
                    attempt,
                    invocationResult.durationMs(),
                    finishReason,
                    normalizedAssistantName,
                    systemPrompt,
                    userPrompt,
                    null,
                    "DeepSeek returned empty content",
                    responseType
                );
                continue;
            }

            String normalizedContent = stripCodeFence(content);
            try {
                T parsed = objectMapper.readValue(normalizedContent, responseType);
                log.info(
                    "AI assistant completed assistant={} runId={} attempt={} model={} finishReason={}",
                    normalizedAssistantName,
                    runId,
                    attempt,
                    actualModel,
                    finishReason
                );
                aiAgentAuditService.recordSuccess(
                    runId,
                    normalizedAssistantName,
                    requestedModel,
                    actualModel,
                    attempt,
                    invocationResult.durationMs(),
                    finishReason,
                    systemPrompt,
                    userPrompt,
                    normalizedContent,
                    responseType
                );
                return new JsonCompletion<>(
                    parsed,
                    actualModel,
                    runId,
                    finishReason,
                    attempt,
                    invocationResult.durationMs()
                );
            } catch (IOException ex) {
                log.warn(
                    "AI assistant returned invalid JSON assistant={} runId={} attempt={} finishReason={} message={}",
                    normalizedAssistantName,
                    runId,
                    attempt,
                    finishReason,
                    ex.getMessage()
                );
                aiAgentAuditService.recordFailure(
                    runId,
                    "INVALID_JSON",
                    requestedModel,
                    actualModel,
                    attempt,
                    invocationResult.durationMs(),
                    finishReason,
                    normalizedAssistantName,
                    systemPrompt,
                    userPrompt,
                    normalizedContent,
                    buildInvalidJsonAuditMessage(finishReason, ex.getMessage()),
                    responseType
                );
                throw new ApiException(HttpStatus.BAD_GATEWAY, buildInvalidJsonUserMessage(finishReason));
            }
        }

        log.warn(
            "AI assistant exhausted retries because response content stayed empty assistant={} runId={}",
            normalizedAssistantName,
            runId
        );
        throw new ApiException(HttpStatus.BAD_GATEWAY, "DeepSeek 返回空内容，请稍后重试");
    }

    private InvocationResult invoke(String assistantName, String runId, int attempt, ChatCompletionRequest payload) {
        String requestBody;
        try {
            requestBody = objectMapper.writeValueAsString(payload);
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "构建 DeepSeek 请求失败");
        }

        HttpRequest request = HttpRequest.newBuilder(URI.create(resolveChatCompletionsUrl()))
            .timeout(Duration.ofMillis(settings.readTimeoutMs()))
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer " + settings.apiKey().trim())
            .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
            .build();

        Instant startedAt = Instant.now();
        String responseBody = null;
        long durationMs = 0L;
        try {
            HttpResponse<String> response = deepSeekHttpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
            );
            responseBody = response.body();
            durationMs = Duration.between(startedAt, Instant.now()).toMillis();
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn(
                    "AI assistant HTTP request failed assistant={} runId={} attempt={} status={} durationMs={}",
                    assistantName,
                    runId,
                    attempt,
                    response.statusCode(),
                    durationMs
                );
                throw new InvokeFailureException(
                    new ApiException(HttpStatus.BAD_GATEWAY, extractErrorMessage(responseBody, response.statusCode())),
                    durationMs,
                    responseBody
                );
            }
            log.info(
                "AI assistant HTTP request succeeded assistant={} runId={} attempt={} status={} durationMs={}",
                assistantName,
                runId,
                attempt,
                response.statusCode(),
                durationMs
            );
            return new InvocationResult(objectMapper.readValue(responseBody, ChatCompletionResponse.class), durationMs);
        } catch (InvokeFailureException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            durationMs = durationMs > 0 ? durationMs : Duration.between(startedAt, Instant.now()).toMillis();
            log.warn("AI assistant HTTP request interrupted assistant={} runId={} attempt={}", assistantName, runId, attempt);
            throw new InvokeFailureException(
                new ApiException(HttpStatus.BAD_GATEWAY, "调用 DeepSeek 时被中断"),
                durationMs,
                responseBody
            );
        } catch (IOException ex) {
            durationMs = durationMs > 0 ? durationMs : Duration.between(startedAt, Instant.now()).toMillis();
            log.warn(
                "AI assistant HTTP request threw I/O error assistant={} runId={} attempt={} message={}",
                assistantName,
                runId,
                attempt,
                ex.getMessage()
            );
            throw new InvokeFailureException(
                new ApiException(HttpStatus.BAD_GATEWAY, "调用 DeepSeek 失败，请检查网络或稍后重试"),
                durationMs,
                responseBody
            );
        }
    }

    private String normalizeAssistantName(String assistantName) {
        return StringUtils.hasText(assistantName) ? assistantName.trim() : DEFAULT_ASSISTANT_NAME;
    }

    private String resolveChatCompletionsUrl() {
        String baseUrl = settings.baseUrl().trim();
        return (baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl) + "/chat/completions";
    }

    private String resolveModel(ChatCompletionResponse response) {
        return response != null && StringUtils.hasText(response.model()) ? response.model() : settings.model();
    }

    private String extractContent(ChatCompletionResponse response) {
        if (response == null || response.choices() == null || response.choices().isEmpty()) {
            return null;
        }
        ChatChoice choice = response.choices().get(0);
        return choice == null || choice.message() == null ? null : choice.message().content();
    }

    private String extractFinishReason(ChatCompletionResponse response) {
        if (response == null || response.choices() == null || response.choices().isEmpty()) {
            return null;
        }
        ChatChoice choice = response.choices().get(0);
        return choice == null ? null : choice.finishReason();
    }

    private String stripCodeFence(String content) {
        String trimmed = content == null ? "" : content.trim();
        if (!trimmed.startsWith("```")) {
            return trimmed;
        }
        int firstLineBreak = trimmed.indexOf('\n');
        if (firstLineBreak < 0) {
            return trimmed;
        }
        String withoutHeader = trimmed.substring(firstLineBreak + 1);
        int closingFence = withoutHeader.lastIndexOf("```");
        return closingFence >= 0 ? withoutHeader.substring(0, closingFence).trim() : withoutHeader.trim();
    }

    private String buildInvalidJsonAuditMessage(String finishReason, String parseMessage) {
        StringBuilder builder = new StringBuilder("DeepSeek returned invalid JSON");
        if (StringUtils.hasText(finishReason)) {
            builder.append(" with finish_reason=").append(finishReason.trim());
        }
        if (StringUtils.hasText(parseMessage)) {
            builder.append(": ").append(parseMessage.trim());
        }
        return builder.toString();
    }

    private String buildInvalidJsonUserMessage(String finishReason) {
        if ("length".equalsIgnoreCase(finishReason)) {
            return "DeepSeek 返回的 JSON 不完整，可能达到了输出长度上限，请稍后重试或缩小请求范围";
        }
        return "DeepSeek 返回了无法解析的 JSON 内容";
    }

    private String extractErrorMessage(String body, int statusCode) {
        if (StringUtils.hasText(body)) {
            try {
                JsonNode root = objectMapper.readTree(body);
                String deepSeekMessage = root.path("error").path("message").asText(null);
                if (StringUtils.hasText(deepSeekMessage)) {
                    return "DeepSeek 调用失败: " + deepSeekMessage;
                }
                String message = root.path("message").asText(null);
                if (StringUtils.hasText(message)) {
                    return "DeepSeek 调用失败: " + message;
                }
            } catch (IOException ignored) {
                // Fall back to the generic status message below.
            }
        }
        return "DeepSeek 调用失败，状态码 " + statusCode;
    }

    public static final class JsonCompletion<T> {

        private final T payload;
        private final String model;
        private final String runId;
        private final String finishReason;
        private final int attempt;
        private final long durationMs;

        public JsonCompletion(T payload, String model) {
            this(payload, model, null, null, 1, 0L);
        }

        public JsonCompletion(T payload,
                              String model,
                              String runId,
                              String finishReason,
                              int attempt,
                              long durationMs) {
            this.payload = payload;
            this.model = model;
            this.runId = runId;
            this.finishReason = finishReason;
            this.attempt = attempt;
            this.durationMs = durationMs;
        }

        public T payload() {
            return payload;
        }

        public String model() {
            return model;
        }

        public String runId() {
            return runId;
        }

        public String finishReason() {
            return finishReason;
        }

        public int attempt() {
            return attempt;
        }

        public long durationMs() {
            return durationMs;
        }
    }

    private record InvocationResult(ChatCompletionResponse response, long durationMs) {
    }

    private static final class InvokeFailureException extends RuntimeException {

        private final ApiException apiException;
        private final Long durationMs;
        private final String responseBody;

        private InvokeFailureException(ApiException apiException, Long durationMs, String responseBody) {
            super(apiException);
            this.apiException = apiException;
            this.durationMs = durationMs;
            this.responseBody = responseBody;
        }

        private ApiException apiException() {
            return apiException;
        }

        private Long durationMs() {
            return durationMs;
        }

        private String responseBody() {
            return responseBody;
        }
    }

    private record ChatCompletionRequest(
        String model,
        List<ChatMessage> messages,
        ResponseFormat response_format,
        double temperature,
        int max_tokens
    ) {
    }

    private record ChatMessage(String role, String content) {
    }

    private record ResponseFormat(String type) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ChatCompletionResponse(
        String model,
        List<ChatChoice> choices
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ChatChoice(
        ChatMessageResponse message,
        @JsonProperty("finish_reason")
        String finishReason
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ChatMessageResponse(
        String role,
        String content
    ) {
    }
}
