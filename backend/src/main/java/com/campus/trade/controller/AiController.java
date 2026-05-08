package com.campus.trade.controller;

import com.campus.trade.dto.AiDtos;
import com.campus.trade.model.UserInfo;
import com.campus.trade.service.AgentOrchestratorService;
import com.campus.trade.service.AuditAssistantService;
import com.campus.trade.service.OracleInsightAssistantService;
import com.campus.trade.service.ProductInsightAssistantService;
import com.campus.trade.service.PublishAssistantService;
import com.campus.trade.service.SellerInsightAssistantService;
import com.campus.trade.service.SupportAssistantService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AgentOrchestratorService agentOrchestratorService;
    private final PublishAssistantService publishAssistantService;
    private final SupportAssistantService supportAssistantService;
    private final AuditAssistantService auditAssistantService;
    private final ProductInsightAssistantService productInsightAssistantService;
    private final SellerInsightAssistantService sellerInsightAssistantService;
    private final OracleInsightAssistantService oracleInsightAssistantService;

    @PostMapping("/publish-assistant/draft")
    public AiDtos.PublishAssistantResponse generatePublishDraft(@Valid @RequestBody AiDtos.PublishAssistantRequest request,
                                                                @AuthenticationPrincipal UserInfo currentUser) {
        return publishAssistantService.generateDraft(currentUser, request);
    }

    @PostMapping("/agent-orchestrator/chat")
    public AiDtos.AgentDeskChatResponse chatWithAgentDesk(@Valid @RequestBody AiDtos.AgentDeskChatRequest request,
                                                          @AuthenticationPrincipal UserInfo currentUser) {
        return agentOrchestratorService.chat(currentUser, request);
    }

    @GetMapping("/agent-orchestrator/sessions")
    public List<AiDtos.AgentDeskSessionSummary> listAgentDeskSessions(@AuthenticationPrincipal UserInfo currentUser) {
        return agentOrchestratorService.listSessions(currentUser);
    }

    @GetMapping("/agent-orchestrator/sessions/{sessionId}")
    public AiDtos.AgentDeskSessionDetail getAgentDeskSession(@PathVariable Long sessionId,
                                                             @AuthenticationPrincipal UserInfo currentUser) {
        return agentOrchestratorService.sessionDetail(sessionId, currentUser);
    }

    @PostMapping("/agent-orchestrator/sessions/{sessionId}/notes")
    public AiDtos.AgentDeskMessageView appendAgentDeskSessionNote(@PathVariable Long sessionId,
                                                                  @Valid @RequestBody AiDtos.AgentDeskSessionNoteRequest request,
                                                                  @AuthenticationPrincipal UserInfo currentUser) {
        return agentOrchestratorService.appendSessionNote(sessionId, currentUser, request);
    }

    @PostMapping("/support-assistant/reply")
    public AiDtos.SupportAssistantResponse generateSupportReply(@Valid @RequestBody AiDtos.SupportAssistantRequest request,
                                                                @AuthenticationPrincipal UserInfo currentUser) {
        return supportAssistantService.generateReplyDraft(currentUser, request);
    }

    @PostMapping("/audit-assistant/product")
    public AiDtos.AuditAssistantResponse generateProductAuditSuggestion(
        @Valid @RequestBody AiDtos.ProductAuditAssistantRequest request,
        @AuthenticationPrincipal UserInfo currentUser
    ) {
        return auditAssistantService.suggestProductAudit(currentUser, request);
    }

    @PostMapping("/audit-assistant/report")
    public AiDtos.AuditAssistantResponse generateReportAuditSuggestion(
        @Valid @RequestBody AiDtos.ReportAuditAssistantRequest request,
        @AuthenticationPrincipal UserInfo currentUser
    ) {
        return auditAssistantService.suggestReportAudit(currentUser, request);
    }

    @PostMapping("/audit-assistant/product/decisions/{decisionId}/apply")
    public AiDtos.AuditAssistantDecisionExecutionResponse applyProductAuditDecision(
        @PathVariable String decisionId,
        @Valid @RequestBody AiDtos.AuditAssistantDecisionApplyRequest request,
        @AuthenticationPrincipal UserInfo currentUser
    ) {
        return auditAssistantService.applyProductAuditDecision(decisionId, currentUser, request);
    }

    @PostMapping("/audit-assistant/report/decisions/{decisionId}/apply")
    public AiDtos.AuditAssistantDecisionExecutionResponse applyReportAuditDecision(
        @PathVariable String decisionId,
        @Valid @RequestBody AiDtos.AuditAssistantDecisionApplyRequest request,
        @AuthenticationPrincipal UserInfo currentUser
    ) {
        return auditAssistantService.applyReportAuditDecision(decisionId, currentUser, request);
    }

    @PostMapping("/product-insight-assistant/summary")
    public AiDtos.ProductInsightAssistantResponse generateProductInsightSummary(
        @Valid @RequestBody AiDtos.ProductInsightAssistantRequest request,
        @AuthenticationPrincipal UserInfo currentUser
    ) {
        return productInsightAssistantService.generateSummary(currentUser, request);
    }

    @PostMapping("/seller-insight-assistant/summary")
    public AiDtos.SellerInsightAssistantResponse generateSellerInsightSummary(
        @Valid @RequestBody AiDtos.SellerInsightAssistantRequest request,
        @AuthenticationPrincipal UserInfo currentUser
    ) {
        return sellerInsightAssistantService.generateSummary(currentUser, request);
    }

    @PostMapping("/oracle-insight-assistant/query")
    public AiDtos.OracleInsightAssistantResponse queryOracleInsight(
        @Valid @RequestBody AiDtos.OracleInsightAssistantRequest request,
        @AuthenticationPrincipal UserInfo currentUser
    ) {
        return oracleInsightAssistantService.answer(currentUser, request);
    }
}
