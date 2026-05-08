package com.campus.trade.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AdminDtos;
import com.campus.trade.dto.AiDtos;
import com.campus.trade.dto.NoticeDtos;
import com.campus.trade.dto.ProductDtos;
import com.campus.trade.dto.ReportDtos;
import com.campus.trade.dto.SupportDtos;
import com.campus.trade.model.AgentDeskSession;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AgentOrchestratorServiceTest {

    @Mock
    private StatsService statsService;

    @Mock
    private ProductService productService;

    @Mock
    private ReportService reportService;

    @Mock
    private SupportService supportService;

    @Mock
    private NoticeService noticeService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditAssistantService auditAssistantService;

    @Mock
    private ProductInsightAssistantService productInsightAssistantService;

    @Mock
    private SellerInsightAssistantService sellerInsightAssistantService;

    @Mock
    private OracleInsightAssistantService oracleInsightAssistantService;

    @Mock
    private SupportAssistantService supportAssistantService;

    @Mock
    private DeepSeekChatService deepSeekChatService;

    @Mock
    private AgentDeskSessionService agentDeskSessionService;

    private AgentOrchestratorService agentOrchestratorService;
    private UserInfo admin;
    private LocalDateTime now;

    @BeforeEach
    void setUp() {
        agentOrchestratorService = new AgentOrchestratorService(
            statsService,
            productService,
            reportService,
            supportService,
            noticeService,
            userRepository,
            auditAssistantService,
            productInsightAssistantService,
            sellerInsightAssistantService,
            oracleInsightAssistantService,
            supportAssistantService,
            deepSeekChatService,
            agentDeskSessionService,
            new ObjectMapper().findAndRegisterModules()
        );

        now = LocalDateTime.of(2026, 4, 22, 20, 0);
        admin = UserInfo.builder()
            .userId(1L)
            .username("admin")
            .role(StatusValues.ROLE_ADMIN)
            .build();

        when(statsService.dashboard()).thenReturn(new AdminDtos.DashboardView(
            23L,
            31L,
            3L,
            18L,
            2L,
            new BigDecimal("2869.50")
        ));
        when(productService.adminProducts(null, null, StatusValues.PRODUCT_PENDING, "createTime", "desc"))
            .thenReturn(List.of(pendingProduct()));
        when(reportService.listReports(null, StatusValues.REPORT_PENDING, "reportTime", "desc"))
            .thenReturn(List.of(pendingReport()));
        when(supportService.listConversations(admin))
            .thenReturn(List.of(unreadConversation()));
        when(supportService.unreadCount(admin))
            .thenReturn(new SupportDtos.UnreadCount(1L));
        when(noticeService.activeNotices())
            .thenReturn(List.of(activeNotice()));
        when(agentDeskSessionService.createSession(eq(admin), anyString()))
            .thenAnswer(invocation -> AgentDeskSession.builder()
                .sessionId(99L)
                .owner(admin)
                .title(invocation.getArgument(1, String.class))
                .createTime(now)
                .lastMessageTime(now)
                .messageCount(0)
                .build());
    }

    @Test
    void chatRoutesChineseSupportReplyMessageToSupportAgent() {
        when(supportAssistantService.generateReplyDraft(eq(admin), any(AiDtos.SupportAssistantRequest.class)))
            .thenReturn(supportReply());

        AiDtos.AgentDeskChatRequest request = new AiDtos.AgentDeskChatRequest();
        request.setMessage("\u8bf7\u5e2e\u6211\u8ddf\u8fdb\u5ba2\u670d\u4f1a\u8bdd18\uff0c\u751f\u6210\u4e00\u6761\u7ba1\u7406\u5458\u56de\u590d\u8349\u7a3f");

        AiDtos.AgentDeskChatResponse response = agentOrchestratorService.chat(admin, request);

        ArgumentCaptor<AiDtos.SupportAssistantRequest> captor = ArgumentCaptor.forClass(AiDtos.SupportAssistantRequest.class);
        verify(supportAssistantService).generateReplyDraft(eq(admin), captor.capture());
        verifyNoInteractions(deepSeekChatService);
        assertThat(captor.getValue().getConversationId()).isEqualTo(18L);
        assertThat(response.intent()).isEqualTo("SUPPORT_REPLY");
        assertThat(response.supportReply()).isNotNull();
        assertThat(response.sessionTitle()).isEqualTo("\u5ba2\u670d\u4f1a\u8bdd #18");
    }

    @Test
    void chatRoutesChineseProductAuditMessageToAuditAgent() {
        when(auditAssistantService.suggestProductAudit(eq(admin), any(AiDtos.ProductAuditAssistantRequest.class)))
            .thenReturn(productAuditSuggestion());

        AiDtos.AgentDeskChatRequest request = new AiDtos.AgentDeskChatRequest();
        request.setMessage("\u8bf7\u5e2e\u6211\u5ba1\u6838\u5546\u54c1142\uff0c\u7ed9\u6211\u4e00\u4e2a\u53ef\u6267\u884c\u5efa\u8bae");

        AiDtos.AgentDeskChatResponse response = agentOrchestratorService.chat(admin, request);

        ArgumentCaptor<AiDtos.ProductAuditAssistantRequest> captor = ArgumentCaptor.forClass(AiDtos.ProductAuditAssistantRequest.class);
        verify(auditAssistantService).suggestProductAudit(eq(admin), captor.capture());
        verifyNoInteractions(deepSeekChatService);
        assertThat(captor.getValue().getProductId()).isEqualTo(142L);
        assertThat(response.intent()).isEqualTo("PRODUCT_AUDIT");
        assertThat(response.auditSuggestion()).isNotNull();
        assertThat(response.sessionTitle()).isEqualTo("\u5546\u54c1\u5ba1\u6838 #142");
    }

    @Test
    void chatRoutesChineseReportAuditMessageToAuditAgent() {
        when(auditAssistantService.suggestReportAudit(eq(admin), any(AiDtos.ReportAuditAssistantRequest.class)))
            .thenReturn(reportAuditSuggestion());

        AiDtos.AgentDeskChatRequest request = new AiDtos.AgentDeskChatRequest();
        request.setMessage("\u8bf7\u5904\u7406\u4e3e\u62a529\uff0c\u5e2e\u6211\u5224\u65ad\u662f\u5426\u53ef\u4ee5\u76f4\u63a5\u6267\u884c");

        AiDtos.AgentDeskChatResponse response = agentOrchestratorService.chat(admin, request);

        ArgumentCaptor<AiDtos.ReportAuditAssistantRequest> captor = ArgumentCaptor.forClass(AiDtos.ReportAuditAssistantRequest.class);
        verify(auditAssistantService).suggestReportAudit(eq(admin), captor.capture());
        verifyNoInteractions(deepSeekChatService);
        assertThat(captor.getValue().getReportId()).isEqualTo(29L);
        assertThat(response.intent()).isEqualTo("REPORT_AUDIT");
        assertThat(response.auditSuggestion()).isNotNull();
        assertThat(response.sessionTitle()).isEqualTo("\u4e3e\u62a5\u5ba1\u6838 #29");
    }

    @Test
    void chatRoutesChineseProductInsightMessageToInsightAgent() {
        when(productInsightAssistantService.generateSummary(eq(admin), any(AiDtos.ProductInsightAssistantRequest.class)))
            .thenReturn(productInsight());

        AiDtos.AgentDeskChatRequest request = new AiDtos.AgentDeskChatRequest();
        request.setMessage("\u8bf7\u5e2e\u6211\u505a\u5e73\u53f0\u5546\u54c1\u6d1e\u5bdf\uff0c\u91cd\u70b9\u770b\u5e93\u5b58\u548c\u70ed\u9500");

        AiDtos.AgentDeskChatResponse response = agentOrchestratorService.chat(admin, request);

        verify(productInsightAssistantService).generateSummary(eq(admin), any(AiDtos.ProductInsightAssistantRequest.class));
        verifyNoInteractions(deepSeekChatService);
        assertThat(response.intent()).isEqualTo("PRODUCT_INSIGHT");
        assertThat(response.productInsight()).isNotNull();
        assertThat(response.sessionTitle()).isEqualTo("\u5546\u54c1\u6d1e\u5bdf");
    }

    @Test
    void chatRoutesChineseSellerInsightMessageToInsightAgent() {
        when(sellerInsightAssistantService.generateSummary(eq(admin), any(AiDtos.SellerInsightAssistantRequest.class)))
            .thenReturn(sellerInsight());

        AiDtos.AgentDeskChatRequest request = new AiDtos.AgentDeskChatRequest();
        request.setMessage("\u5e2e\u6211\u770b\u4e0b\u5356\u5bb6\u753b\u50cf\u548c\u4fe1\u8a89\u98ce\u9669\u5206\u5e03");

        AiDtos.AgentDeskChatResponse response = agentOrchestratorService.chat(admin, request);

        verify(sellerInsightAssistantService).generateSummary(eq(admin), any(AiDtos.SellerInsightAssistantRequest.class));
        verifyNoInteractions(deepSeekChatService);
        assertThat(response.intent()).isEqualTo("SELLER_INSIGHT");
        assertThat(response.sellerInsight()).isNotNull();
        assertThat(response.sessionTitle()).isEqualTo("\u5356\u5bb6\u6d1e\u5bdf");
    }

    @Test
    void chatRoutesChineseOracleMessageToOracleAgent() {
        when(oracleInsightAssistantService.answer(eq(admin), any(AiDtos.OracleInsightAssistantRequest.class)))
            .thenReturn(oracleInsight());

        AiDtos.AgentDeskChatRequest request = new AiDtos.AgentDeskChatRequest();
        request.setMessage("\u8bf7\u67e5\u6570\u636e\u5e93\u548cAI agent\u72b6\u6001\uff0c\u770b\u770b\u6700\u8fd1deepseek\u8c03\u7528\u662f\u5426\u6b63\u5e38");

        AiDtos.AgentDeskChatResponse response = agentOrchestratorService.chat(admin, request);

        ArgumentCaptor<AiDtos.OracleInsightAssistantRequest> captor = ArgumentCaptor.forClass(AiDtos.OracleInsightAssistantRequest.class);
        verify(oracleInsightAssistantService).answer(eq(admin), captor.capture());
        verifyNoInteractions(deepSeekChatService);
        assertThat(captor.getValue().getScope()).isEqualTo("AGENT");
        assertThat(response.intent()).isEqualTo("ORACLE_INSIGHT");
        assertThat(response.oracleInsight()).isNotNull();
        assertThat(response.sessionTitle()).isEqualTo("Oracle / Agent \u5206\u6790");
    }

    @Test
    void chatKeepsChineseBacklogQuestionOnBacklogSummary() {
        AiDtos.AgentDeskChatRequest request = new AiDtos.AgentDeskChatRequest();
        request.setMessage("\u73b0\u5728\u9700\u8981\u5904\u7406\u4ec0\u4e48");

        AiDtos.AgentDeskChatResponse response = agentOrchestratorService.chat(admin, request);

        verifyNoInteractions(
            deepSeekChatService,
            auditAssistantService,
            productInsightAssistantService,
            sellerInsightAssistantService,
            oracleInsightAssistantService,
            supportAssistantService
        );
        assertThat(response.intent()).isEqualTo("BACKLOG_SUMMARY");
        assertThat(response.backlog()).isNotNull();
        assertThat(response.taskCards()).isNotEmpty();
    }

    private ProductDtos.ProductCard pendingProduct() {
        return new ProductDtos.ProductCard(
            142L,
            "\u624b\u673a\u76f8\u673a\u901a\u7528\u4e09\u811a\u67b6",
            "\u4e91\u53f0\u5f0f\u4e09\u811a\u67b6",
            new BigDecimal("64.00"),
            StatusValues.PRODUCT_PENDING,
            StatusValues.PRODUCT_LISTING_SALE,
            now.minusHours(2),
            null,
            5L,
            "\u6570\u7801",
            7L,
            "seller_demo",
            4.8,
            12L,
            false,
            true,
            1,
            0,
            0,
            1
        );
    }

    private ReportDtos.ReportView pendingReport() {
        return new ReportDtos.ReportView(
            29L,
            8L,
            "buyer_demo",
            142L,
            "\u624b\u673a\u76f8\u673a\u901a\u7528\u4e09\u811a\u67b6",
            7L,
            "seller_demo",
            "\u5546\u54c1\u63cf\u8ff0\u4fe1\u606f\u4e0d\u591f\u5b8c\u6574",
            StatusValues.REPORT_PENDING,
            null,
            now.minusMinutes(40),
            null
        );
    }

    private SupportDtos.ConversationSummary unreadConversation() {
        return new SupportDtos.ConversationSummary(
            18L,
            8L,
            "buyer_demo",
            StatusValues.ROLE_USER,
            now.minusHours(4),
            now.minusMinutes(10),
            "\u5df2\u4ed8\u6b3e\u4f46\u8fd8\u6ca1\u6536\u5230\u8f6c\u8d60\u622a\u56fe",
            8L,
            "buyer_demo",
            StatusValues.ROLE_USER,
            1,
            true
        );
    }

    private NoticeDtos.NoticeView activeNotice() {
        return new NoticeDtos.NoticeView(
            5L,
            "\u7cfb\u7edf\u7ef4\u62a4\u901a\u77e5",
            "\u4eca\u665a23\u70b9\u8fdb\u884c\u7cfb\u7edf\u7ef4\u62a4",
            "NOTICE",
            StatusValues.NOTICE_ACTIVE,
            true,
            now.minusDays(1),
            now.minusHours(12),
            1L,
            "admin"
        );
    }

    private AiDtos.SupportAssistantResponse supportReply() {
        return new AiDtos.SupportAssistantResponse(
            "\u7528\u6237\u5df2\u652f\u4ed8\u4f46\u8fd8\u672a\u6536\u5230\u8f6c\u8d60\u622a\u56fe",
            "\u4f60\u597d\uff0c\u6211\u4f1a\u5148\u5e2e\u4f60\u6838\u5bf9\u8fd9\u7b14\u8ba2\u5355\uff0c\u8bf7\u518d\u786e\u8ba4\u4e00\u4e0b\u8ba2\u5355\u53f7\u3002",
            List.of("\u8ba2\u5355\u53f7"),
            List.of(),
            true,
            "high",
            "deepseek-chat"
        );
    }

    private AiDtos.AuditAssistantResponse productAuditSuggestion() {
        return new AiDtos.AuditAssistantResponse(
            "PRODUCT",
            "\u5f53\u524d\u5546\u54c1\u9700\u8981\u8865\u5145\u56fe\u7247\u540e\u518d\u5ba1\u6838",
            "REVIEW_MANUALLY",
            "\u8bf7\u8865\u5145\u5b9e\u62cd\u56fe\u548c\u627f\u91cd\u8bf4\u660e",
            List.of("\u5b9e\u62cd\u56fe\u4e0d\u8db3"),
            List.of(),
            List.of("\u5b9e\u62cd\u56fe"),
            true,
            "medium",
            "deepseek-chat",
            "run-product-142",
            "decision-product-142",
            "PROPOSED",
            142L,
            false
        );
    }

    private AiDtos.AuditAssistantResponse reportAuditSuggestion() {
        return new AiDtos.AuditAssistantResponse(
            "REPORT",
            "\u4e3e\u62a529\u9700\u8981\u4eba\u5de5\u590d\u6838",
            "REVIEW_MANUALLY",
            "\u8bf7\u7ed3\u5408\u66f4\u591a\u8bc1\u636e\u518d\u51b3\u5b9a",
            List.of("\u73b0\u6709\u8bc1\u636e\u4e0d\u8db3"),
            List.of(),
            List.of("\u804a\u5929\u622a\u56fe"),
            true,
            "medium",
            "deepseek-chat",
            "run-report-29",
            "decision-report-29",
            "PROPOSED",
            29L,
            false
        );
    }

    private AiDtos.ProductInsightAssistantResponse productInsight() {
        return new AiDtos.ProductInsightAssistantResponse(
            "\u57fa\u4e8e\u5f53\u524d\u5e73\u53f0\u5546\u54c1\u5feb\u7167",
            now,
            "\u5e73\u53f0\u9700\u8981\u5173\u6ce8\u70ed\u9500\u548c\u6ede\u9500\u5546\u54c1",
            "\u5e93\u5b58\u548c\u70ed\u9500\u96c6\u4e2d\u5ea6\u8f83\u9ad8",
            List.of("\u6570\u7801\u7c7b\u9500\u91cf\u66f4\u6d3b\u8dc3"),
            List.of("\u957f\u5c3e\u5546\u54c1\u8f6c\u5316\u504f\u6162"),
            List.of("\u6570\u7801\u548c\u6559\u6750\u662f\u4e3b\u529b\u7c7b\u76ee"),
            List.of("\u4f18\u5148\u590d\u6838\u6ede\u9500\u5546\u54c1"),
            List.of(),
            true,
            "high",
            "deepseek-chat"
        );
    }

    private AiDtos.SellerInsightAssistantResponse sellerInsight() {
        return new AiDtos.SellerInsightAssistantResponse(
            "\u57fa\u4e8e\u5356\u5bb6\u4fe1\u8a89\u5feb\u7167",
            now,
            12L,
            8L,
            2L,
            1L,
            1L,
            "\u5f53\u524d\u5356\u5bb6\u4fe1\u8a89\u5206\u5c42\u5df2\u5f62\u6210",
            "\u9ad8\u4fe1\u8a89\u5356\u5bb6\u4e0e\u98ce\u9669\u5356\u5bb6\u5747\u6709\u660e\u786e\u4fe1\u53f7",
            List.of("\u53ef\u4f18\u5148\u4fe1\u4efb seller_high"),
            List.of("\u9700\u8981\u5173\u6ce8 seller_risk"),
            List.of("\u90e8\u5206\u65b0\u5356\u5bb6\u6837\u672c\u4ecd\u7136\u4e0d\u8db3"),
            List.of(new AiDtos.SellerInsightTarget(7L, "seller_high", "\u9ad8\u4fe1\u8a89\u5356\u5bb6", "high", 90, 12L, 5L, 0L)),
            List.of(new AiDtos.SellerInsightTarget(9L, "seller_risk", "\u9700\u91cd\u70b9\u5173\u6ce8", "medium", 45, 8L, 4L, 1L)),
            List.of(new AiDtos.SellerInsightTarget(10L, "seller_new", "\u753b\u50cf\u5f62\u6210\u4e2d", "low", 52, 2L, 1L, 0L)),
            List.of("\u5148\u770b\u98ce\u9669\u5356\u5bb6\u8fd1\u671f\u8bb0\u5f55"),
            List.of(),
            true,
            "high",
            "deepseek-chat"
        );
    }

    private AiDtos.OracleInsightAssistantResponse oracleInsight() {
        return new AiDtos.OracleInsightAssistantResponse(
            "\u57fa\u4e8eOracle\u5bf9\u8c61\u548cAI\u5ba1\u8ba1\u65e5\u5fd7",
            now,
            "\u8bf7\u67e5\u6570\u636e\u5e93\u548cAI agent\u72b6\u6001",
            "\u6700\u8fd1AI agent\u6574\u4f53\u8fd0\u884c\u6b63\u5e38",
            "\u53ef\u4ee5\u4eceAI_AGENT\u548cAI_AGENT_DECISION\u7ee7\u7eed\u8ddf\u8fdb",
            List.of("publish-assistant \u8fd1\u671f\u6210\u529f\u7387\u826f\u597d"),
            List.of("\u7ee7\u7eed\u5173\u6ce8 INVALID_JSON \u7c7b\u5931\u8d25"),
            List.of(),
            List.of(new AiDtos.OracleToolCall("readAgentRuns", "AI \u8fd0\u884c\u5feb\u7167", "\u8bfb\u53d6AI\u6700\u8fd1\u8fd0\u884c\u8bb0\u5f55", 3L, List.of("BUSINESS_AUDIT_LOG"))),
            List.of(new AiDtos.OracleSourceRef("BUSINESS_AUDIT_LOG", "TABLE", "\u8bfb\u53d6AI\u5ba1\u8ba1\u65e5\u5fd7")),
            true,
            "high",
            "deepseek-chat"
        );
    }
}
