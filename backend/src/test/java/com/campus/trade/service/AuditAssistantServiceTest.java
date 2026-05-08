package com.campus.trade.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AiDtos;
import com.campus.trade.dto.AdminDtos;
import com.campus.trade.dto.CategoryDtos;
import com.campus.trade.dto.ProductDtos;
import com.campus.trade.dto.ReportDtos;
import com.campus.trade.dto.UserDtos;
import com.campus.trade.model.UserInfo;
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
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class AuditAssistantServiceTest {

    @Mock
    private ProductService productService;

    @Mock
    private ReportService reportService;

    @Mock
    private DeepSeekChatService deepSeekChatService;

    @Mock
    private AiAgentAuditService aiAgentAuditService;

    private AuditAssistantService auditAssistantService;

    @BeforeEach
    void setUp() {
        auditAssistantService = new AuditAssistantService(
            productService,
            reportService,
            deepSeekChatService,
            aiAgentAuditService,
            new ObjectMapper()
        );
    }

    @Test
    void suggestProductAuditRejectsNormalUser() {
        UserInfo user = UserInfo.builder()
            .userId(2L)
            .username("student")
            .role(StatusValues.ROLE_USER)
            .build();
        AiDtos.ProductAuditAssistantRequest request = new AiDtos.ProductAuditAssistantRequest();
        request.setProductId(100L);

        assertThatThrownBy(() -> auditAssistantService.suggestProductAudit(user, request))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException apiException = (ApiException) error;
                assertThat(apiException.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
            });
    }

    @Test
    void suggestProductAuditUsesDeepSeekRecommendationAndCreatesProposal() {
        UserInfo admin = adminUser();
        AiDtos.ProductAuditAssistantRequest request = new AiDtos.ProductAuditAssistantRequest();
        request.setProductId(100L);

        ProductDtos.ProductDetail detail = productDetail(100L, StatusValues.PRODUCT_PENDING);

        when(productService.getProduct(request.getProductId(), admin)).thenReturn(detail);
        when(deepSeekChatService.completeJson(any(), any(), any(), eq(AuditAssistantCompletionPayload.class)))
            .thenReturn(new DeepSeekChatService.JsonCompletion<>(
                new AuditAssistantCompletionPayload(
                    "商品信息基本完整，适合通过审核",
                    "APPROVE",
                    "商品信息较完整，审核通过。",
                    List.of("标题与描述较清晰", "价格和分类明确"),
                    List.of(),
                    List.of("建议补充更清晰的图片"),
                    Boolean.TRUE,
                    "high"
                ),
                "deepseek-chat",
                "run-product-1",
                "stop",
                1,
                1200L
            ));

        AiDtos.AuditAssistantResponse response = auditAssistantService.suggestProductAudit(admin, request);

        assertThat(response.entityType()).isEqualTo("PRODUCT");
        assertThat(response.recommendedAction()).isEqualTo("APPROVE");
        assertThat(response.suggestedNote()).contains("审核通过");
        assertThat(response.decisionReasons()).contains("标题与描述较清晰");
        assertThat(response.missingInformation()).contains("建议补充更清晰的图片");
        assertThat(response.agentRunId()).isEqualTo("run-product-1");
        assertThat(response.decisionId()).isNotBlank();
        assertThat(response.decisionStatus()).isEqualTo("PROPOSED");
        assertThat(response.targetId()).isEqualTo(100L);
        assertThat(response.canApplyDirectly()).isTrue();
        verify(aiAgentAuditService).recordDecisionProposal(any(AiAgentAuditService.AgentDecisionProposal.class));
    }

    @Test
    void suggestReportAuditUsesDeepSeekRecommendationAndCreatesProposal() {
        UserInfo admin = adminUser();
        AiDtos.ReportAuditAssistantRequest request = new AiDtos.ReportAuditAssistantRequest();
        request.setReportId(88L);

        ReportDtos.ReportView report = new ReportDtos.ReportView(
            88L,
            2L,
            "buyer_alice",
            100L,
            "二手教材",
            3L,
            "student",
            "疑似描述不完整，版本信息不清晰",
            StatusValues.REPORT_PENDING,
            null,
            LocalDateTime.now().minusHours(1),
            null
        );

        when(reportService.adminReportDetail(request.getReportId(), admin)).thenReturn(report);
        when(productService.getProduct(report.productId(), admin)).thenReturn(productDetail(report.productId(), StatusValues.PRODUCT_ON_SALE));
        when(deepSeekChatService.completeJson(any(), any(), any(), eq(AuditAssistantCompletionPayload.class)))
            .thenReturn(new DeepSeekChatService.JsonCompletion<>(
                new AuditAssistantCompletionPayload(
                    "当前举报依据不足，更适合驳回",
                    "REJECT_REPORT",
                    "当前证据不足，暂不支持该举报结论。",
                    List.of("举报理由偏笼统", "商品页面暂无明显违规表述"),
                    List.of(),
                    List.of("可补充截图或更具体的证据"),
                    Boolean.TRUE,
                    "medium"
                ),
                "deepseek-chat",
                "run-report-1",
                "stop",
                1,
                980L
            ));

        AiDtos.AuditAssistantResponse response = auditAssistantService.suggestReportAudit(admin, request);

        assertThat(response.entityType()).isEqualTo("REPORT");
        assertThat(response.recommendedAction()).isEqualTo("REJECT_REPORT");
        assertThat(response.suggestedNote()).contains("证据不足");
        assertThat(response.model()).isEqualTo("deepseek-chat");
        assertThat(response.agentRunId()).isEqualTo("run-report-1");
        assertThat(response.decisionId()).isNotBlank();
        assertThat(response.targetId()).isEqualTo(88L);
        assertThat(response.canApplyDirectly()).isTrue();
        verify(aiAgentAuditService).recordDecisionProposal(any(AiAgentAuditService.AgentDecisionProposal.class));
    }

    @Test
    void applyProductAuditDecisionExecutesRecommendedAction() {
        UserInfo admin = adminUser();
        AiDtos.AuditAssistantDecisionApplyRequest request = new AiDtos.AuditAssistantDecisionApplyRequest();
        request.setConfirmedAction("APPROVE");

        AiAgentAuditService.AgentDecisionProposalSnapshot proposal = new AiAgentAuditService.AgentDecisionProposalSnapshot(
            1L,
            "decision-product-1",
            "audit-assistant-product",
            "PRODUCT",
            100L,
            StatusValues.PRODUCT_PENDING,
            "run-product-1",
            "deepseek-chat",
            "APPROVE",
            true,
            "商品信息基本完整，适合通过审核",
            "商品信息较完整，审核通过。",
            List.of("标题与描述较清晰"),
            List.of(),
            List.of(),
            true,
            "high",
            1L,
            "admin",
            LocalDateTime.now().minusMinutes(1)
        );

        when(aiAgentAuditService.requireDecisionProposal("decision-product-1")).thenReturn(proposal);
        when(aiAgentAuditService.hasExecutedDecision("decision-product-1")).thenReturn(false);
        when(productService.auditProduct(eq(100L), any(AdminDtos.AuditRequest.class), eq(admin)))
            .thenReturn(productDetail(100L, StatusValues.PRODUCT_ON_SALE));

        AiDtos.AuditAssistantDecisionExecutionResponse response = auditAssistantService.applyProductAuditDecision(
            "decision-product-1",
            admin,
            request
        );

        ArgumentCaptor<AdminDtos.AuditRequest> captor = ArgumentCaptor.forClass(AdminDtos.AuditRequest.class);
        verify(productService).auditProduct(eq(100L), captor.capture(), eq(admin));
        assertThat(captor.getValue().getApproved()).isTrue();
        assertThat(captor.getValue().getAuditComment()).isEqualTo("商品信息较完整，审核通过。");
        assertThat(response.executionStatus()).isEqualTo("EXECUTED");
        assertThat(response.appliedAction()).isEqualTo("APPROVE");
        assertThat(response.resultStatus()).isEqualTo(StatusValues.PRODUCT_ON_SALE);
        assertThat(response.product()).isNotNull();
        assertThat(response.report()).isNull();
        verify(aiAgentAuditService).recordDecisionExecuted(
            eq("decision-product-1"),
            eq("audit-assistant-product"),
            eq("PRODUCT"),
            eq(100L),
            eq(StatusValues.PRODUCT_PENDING),
            eq("run-product-1"),
            eq(1L),
            eq("admin"),
            eq("APPROVE"),
            eq("商品信息较完整，审核通过。"),
            eq(StatusValues.PRODUCT_ON_SALE)
        );
    }

    @Test
    void applyProductAuditDecisionBlocksManualReviewRecommendation() {
        UserInfo admin = adminUser();
        AiDtos.AuditAssistantDecisionApplyRequest request = new AiDtos.AuditAssistantDecisionApplyRequest();
        request.setConfirmedAction("REVIEW_MANUALLY");

        AiAgentAuditService.AgentDecisionProposalSnapshot proposal = new AiAgentAuditService.AgentDecisionProposalSnapshot(
            1L,
            "decision-product-2",
            "audit-assistant-product",
            "PRODUCT",
            100L,
            StatusValues.PRODUCT_PENDING,
            "run-product-2",
            "deepseek-chat",
            "REVIEW_MANUALLY",
            false,
            "当前信息不足，需要人工复核",
            "建议管理员进一步人工核查。",
            List.of("描述存在模糊点"),
            List.of("可能存在信息缺失"),
            List.of("补充更多实物图片"),
            true,
            "low",
            1L,
            "admin",
            LocalDateTime.now().minusMinutes(1)
        );

        when(aiAgentAuditService.requireDecisionProposal("decision-product-2")).thenReturn(proposal);
        when(aiAgentAuditService.hasExecutedDecision("decision-product-2")).thenReturn(false);

        assertThatThrownBy(() -> auditAssistantService.applyProductAuditDecision("decision-product-2", admin, request))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> assertThat(((ApiException) error).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        verify(aiAgentAuditService).recordDecisionBlocked(
            eq("decision-product-2"),
            eq("audit-assistant-product"),
            eq("PRODUCT"),
            eq(100L),
            eq(StatusValues.PRODUCT_PENDING),
            eq("run-product-2"),
            eq(1L),
            eq("admin"),
            eq("REVIEW_MANUALLY"),
            eq(null),
            eq("当前 AI 建议需要人工复核，不能直接执行")
        );
    }

    @Test
    void applyReportAuditDecisionExecutesRecommendedAction() {
        UserInfo admin = adminUser();
        AiDtos.AuditAssistantDecisionApplyRequest request = new AiDtos.AuditAssistantDecisionApplyRequest();
        request.setConfirmedAction("REJECT_REPORT");
        request.setFinalNote("当前证据不足，暂不支持该举报结论。");

        AiAgentAuditService.AgentDecisionProposalSnapshot proposal = new AiAgentAuditService.AgentDecisionProposalSnapshot(
            1L,
            "decision-report-1",
            "audit-assistant-report",
            "REPORT",
            88L,
            StatusValues.REPORT_PENDING,
            "run-report-1",
            "deepseek-chat",
            "REJECT_REPORT",
            true,
            "当前举报依据不足，更适合驳回",
            "当前证据不足，暂不支持该举报结论。",
            List.of("举报理由偏笼统"),
            List.of(),
            List.of("可补充截图或更具体的证据"),
            true,
            "medium",
            1L,
            "admin",
            LocalDateTime.now().minusMinutes(1)
        );

        ReportDtos.ReportView processed = new ReportDtos.ReportView(
            88L,
            2L,
            "buyer_alice",
            100L,
            "二手教材",
            3L,
            "student",
            "疑似描述不完整，版本信息不清晰",
            StatusValues.REPORT_REJECTED,
            "当前证据不足，暂不支持该举报结论。",
            LocalDateTime.now().minusHours(1),
            LocalDateTime.now()
        );

        when(aiAgentAuditService.requireDecisionProposal("decision-report-1")).thenReturn(proposal);
        when(aiAgentAuditService.hasExecutedDecision("decision-report-1")).thenReturn(false);
        when(reportService.processReport(eq(88L), any(ReportDtos.ReportProcessRequest.class), eq(admin))).thenReturn(processed);

        AiDtos.AuditAssistantDecisionExecutionResponse response = auditAssistantService.applyReportAuditDecision(
            "decision-report-1",
            admin,
            request
        );

        ArgumentCaptor<ReportDtos.ReportProcessRequest> captor = ArgumentCaptor.forClass(ReportDtos.ReportProcessRequest.class);
        verify(reportService).processReport(eq(88L), captor.capture(), eq(admin));
        assertThat(captor.getValue().getApproved()).isFalse();
        assertThat(captor.getValue().getNote()).isEqualTo("当前证据不足，暂不支持该举报结论。");
        assertThat(response.executionStatus()).isEqualTo("EXECUTED");
        assertThat(response.appliedAction()).isEqualTo("REJECT_REPORT");
        assertThat(response.resultStatus()).isEqualTo(StatusValues.REPORT_REJECTED);
        assertThat(response.product()).isNull();
        assertThat(response.report()).isNotNull();
        verify(aiAgentAuditService).recordDecisionExecuted(
            eq("decision-report-1"),
            eq("audit-assistant-report"),
            eq("REPORT"),
            eq(88L),
            eq(StatusValues.REPORT_PENDING),
            eq("run-report-1"),
            eq(1L),
            eq("admin"),
            eq("REJECT_REPORT"),
            eq("当前证据不足，暂不支持该举报结论。"),
            eq(StatusValues.REPORT_REJECTED)
        );
    }

    private UserInfo adminUser() {
        return UserInfo.builder()
            .userId(1L)
            .username("admin")
            .role(StatusValues.ROLE_ADMIN)
            .build();
    }

    private ProductDtos.ProductDetail productDetail(Long productId, String status) {
        return new ProductDtos.ProductDetail(
            productId,
            "二手教材",
            "九成新，适合大学课程复习。",
            new BigDecimal("25.00"),
            status,
            StatusValues.PRODUCT_LISTING_SALE,
            LocalDateTime.now().minusDays(1),
            "等待管理员审核",
            new CategoryDtos.CategoryView(1L, "教材"),
            new UserDtos.UserProfile(
                3L,
                "student",
                "student@example.com",
                "13900000000",
                StatusValues.ROLE_USER,
                LocalDateTime.now().minusMonths(3),
                4.7,
                12L,
                null
            ),
            true,
            true,
            1,
            0,
            0,
            1,
            List.of(
                new ProductDtos.ProductAuditLogView(
                    1L,
                    "CREATE",
                    null,
                    StatusValues.PRODUCT_PENDING,
                    "等待审核",
                    LocalDateTime.now().minusDays(1),
                    3L,
                    "student"
                )
            ),
            false
        );
    }
}
