package com.campus.trade.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AdminDtos;
import com.campus.trade.dto.AiDtos;
import com.campus.trade.model.UserInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OracleInsightAssistantServiceTest {

    @Mock
    private StatsService statsService;

    @Mock
    private ProductService productService;

    @Mock
    private UserService userService;

    @Mock
    private ReportService reportService;

    @Mock
    private NoticeService noticeService;

    @Mock
    private OrderService orderService;

    @Mock
    private OracleAnalyticsService oracleAnalyticsService;

    @Mock
    private OracleFeatureService oracleFeatureService;

    @Mock
    private AiAgentAuditService aiAgentAuditService;

    @Mock
    private DeepSeekChatService deepSeekChatService;

    private ObjectMapper objectMapper;
    private OracleInsightAssistantService oracleInsightAssistantService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();
        oracleInsightAssistantService = new OracleInsightAssistantService(
            statsService,
            productService,
            userService,
            reportService,
            noticeService,
            orderService,
            oracleAnalyticsService,
            oracleFeatureService,
            aiAgentAuditService,
            deepSeekChatService,
            objectMapper
        );
    }

    @Test
    void answerIncludesAgentRunsToolWhenQuestionMentionsAgent() throws Exception {
        when(statsService.dashboard()).thenReturn(new AdminDtos.DashboardView(
            20L,
            8L,
            1L,
            6L,
            0L,
            new BigDecimal("1888.00")
        ));
        when(aiAgentAuditService.healthSnapshot(any(), any())).thenReturn(
            new AiAgentAuditService.AgentHealthSnapshot(
                4L,
                3L,
                1L,
                75,
                920L,
                1800L,
                LocalDateTime.of(2026, 4, 21, 20, 10),
                null,
                null,
                List.of(
                    new AiAgentAuditService.AssistantHealthSignal(
                        "publish-assistant",
                        3L,
                        3L,
                        0L,
                        100,
                        820L,
                        1200L,
                        "SUCCESS",
                        LocalDateTime.of(2026, 4, 21, 20, 10),
                        "run-001"
                    )
                ),
                List.of(
                    new AiAgentAuditService.AgentFailureSignal(
                        "run-000",
                        "oracle-insight-assistant",
                        "INVALID_JSON",
                        "DeepSeek returned invalid JSON",
                        "length",
                        LocalDateTime.of(2026, 4, 21, 19, 58)
                    )
                )
            )
        );
        when(aiAgentAuditService.recentRuns(anyInt(), any(), any())).thenReturn(List.of(
            new AiAgentAuditService.AgentRunSnapshot(
                101L,
                "publish-assistant",
                "SUCCESS",
                "CAMPUS_TRADE_APP",
                "deepseek-chat",
                "AI_AGENT",
                "SUCCESS",
                LocalDateTime.of(2026, 4, 21, 20, 10),
                objectMapper.readTree("""
                    {
                      "runId": "run-001",
                      "assistantName": "publish-assistant",
                      "requestedModel": "deepseek-chat",
                      "responseType": "PublishAssistantCompletionPayload"
                    }
                    """),
                objectMapper.readTree("""
                    {
                      "runId": "run-001",
                      "runStatus": "SUCCESS",
                      "actualModel": "deepseek-chat",
                      "attempt": 1,
                      "durationMs": 820,
                      "finishReason": "stop"
                    }
                    """),
                "AI assistant completed successfully"
            )
        ));
        when(deepSeekChatService.completeJson(
            eq("oracle-insight-assistant"),
            anyString(),
            anyString(),
            eq(OracleInsightAssistantCompletionPayload.class)
        )).thenReturn(new DeepSeekChatService.JsonCompletion<>(
            new OracleInsightAssistantCompletionPayload(
                "最近 AI 助手调用总体稳定。",
                "结合 BUSINESS_AUDIT_LOG 中的 AI_AGENT 审计记录，publish-assistant 最近一次调用成功，最近样本成功率为 75%。",
                List.of("publish-assistant 最近一次调用成功"),
                List.of("继续关注 INVALID_JSON 等失败类型是否集中出现"),
                List.of("这里只反映最近受控快照，不代表全部历史"),
                "high"
            ),
            "deepseek-chat"
        ));

        UserInfo admin = UserInfo.builder()
            .userId(1L)
            .username("admin")
            .role(StatusValues.ROLE_ADMIN)
            .build();
        AiDtos.OracleInsightAssistantRequest request = new AiDtos.OracleInsightAssistantRequest();
        request.setQuestion("最近 agent 调用是否正常？");

        AiDtos.OracleInsightAssistantResponse response = oracleInsightAssistantService.answer(admin, request);

        assertThat(response.toolCalls())
            .extracting(AiDtos.OracleToolCall::toolName)
            .contains("readAgentRuns");
        assertThat(response.oracleSources())
            .extracting(AiDtos.OracleSourceRef::objectName)
            .contains("BUSINESS_AUDIT_LOG");
        assertThat(response.answer()).contains("AI_AGENT");
        assertThat(response.model()).isEqualTo("deepseek-chat");
    }
}
