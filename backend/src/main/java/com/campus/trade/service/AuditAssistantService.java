package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AiDtos;
import com.campus.trade.dto.AdminDtos;
import com.campus.trade.dto.ProductDtos;
import com.campus.trade.dto.ReportDtos;
import com.campus.trade.dto.UserDtos;
import com.campus.trade.model.UserInfo;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class AuditAssistantService {

    private static final int MAX_LIST_ITEMS = 5;
    private static final int MAX_AUDIT_LOGS = 6;

    private final ProductService productService;
    private final ReportService reportService;
    private final DeepSeekChatService deepSeekChatService;
    private final AiAgentAuditService aiAgentAuditService;
    private final ObjectMapper objectMapper;

    public AiDtos.AuditAssistantResponse suggestProductAudit(UserInfo currentUser, AiDtos.ProductAuditAssistantRequest request) {
        ensureAdmin(currentUser);
        ProductDtos.ProductDetail detail = productService.getProduct(request.getProductId(), currentUser);
        if (!StatusValues.PRODUCT_PENDING.equals(detail.status())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "仅待审核商品可以使用审核助手");
        }

        ProductAuditContext context = buildProductContext(detail, request.getDecisionGoal());
        DeepSeekChatService.JsonCompletion<AuditAssistantCompletionPayload> completion = deepSeekChatService.completeJson(
            "audit-assistant-product",
            buildProductSystemPrompt(),
            buildProductUserPrompt(context),
            AuditAssistantCompletionPayload.class
        );

        String normalizedAction = normalizeProductAction(completion.payload().recommendedAction());
        String decisionId = UUID.randomUUID().toString();
        boolean canApplyDirectly = canApplyProductAction(normalizedAction);
        aiAgentAuditService.recordDecisionProposal(new AiAgentAuditService.AgentDecisionProposal(
            decisionId,
            "audit-assistant-product",
            "PRODUCT",
            detail.productId(),
            detail.status(),
            currentUser.getUserId(),
            currentUser.getUsername(),
            completion.runId(),
            completion.model(),
            normalizedAction,
            canApplyDirectly,
            fallbackText(completion.payload().summary(), "需要管理员进一步审核"),
            fallbackText(completion.payload().suggestedNote(), fallbackNote(normalizedAction)),
            sanitizeList(completion.payload().decisionReasons()),
            sanitizeList(completion.payload().riskFlags()),
            sanitizeList(completion.payload().missingInformation()),
            true,
            normalizeConfidence(completion.payload().confidence())
        ));

        return toResponse(
            "PRODUCT",
            detail.productId(),
            completion.payload(),
            completion.model(),
            normalizedAction,
            completion.runId(),
            decisionId,
            canApplyDirectly
        );
    }

    public AiDtos.AuditAssistantResponse suggestReportAudit(UserInfo currentUser, AiDtos.ReportAuditAssistantRequest request) {
        ensureAdmin(currentUser);
        ReportDtos.ReportView report = reportService.adminReportDetail(request.getReportId(), currentUser);
        if (!StatusValues.REPORT_PENDING.equals(report.status())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "仅待处理举报可以使用审核助手");
        }

        ProductDtos.ProductDetail product = productService.getProduct(report.productId(), currentUser);
        ReportAuditContext context = buildReportContext(report, product, request.getDecisionGoal());
        DeepSeekChatService.JsonCompletion<AuditAssistantCompletionPayload> completion = deepSeekChatService.completeJson(
            "audit-assistant-report",
            buildReportSystemPrompt(),
            buildReportUserPrompt(context),
            AuditAssistantCompletionPayload.class
        );

        String normalizedAction = normalizeReportAction(completion.payload().recommendedAction());
        String decisionId = UUID.randomUUID().toString();
        boolean canApplyDirectly = canApplyReportAction(normalizedAction);
        aiAgentAuditService.recordDecisionProposal(new AiAgentAuditService.AgentDecisionProposal(
            decisionId,
            "audit-assistant-report",
            "REPORT",
            report.reportId(),
            report.status(),
            currentUser.getUserId(),
            currentUser.getUsername(),
            completion.runId(),
            completion.model(),
            normalizedAction,
            canApplyDirectly,
            fallbackText(completion.payload().summary(), "需要管理员进一步审核"),
            fallbackText(completion.payload().suggestedNote(), fallbackNote(normalizedAction)),
            sanitizeList(completion.payload().decisionReasons()),
            sanitizeList(completion.payload().riskFlags()),
            sanitizeList(completion.payload().missingInformation()),
            true,
            normalizeConfidence(completion.payload().confidence())
        ));

        return toResponse(
            "REPORT",
            report.reportId(),
            completion.payload(),
            completion.model(),
            normalizedAction,
            completion.runId(),
            decisionId,
            canApplyDirectly
        );
    }

    public AiDtos.AuditAssistantDecisionExecutionResponse applyProductAuditDecision(String decisionId,
                                                                                    UserInfo currentUser,
                                                                                    AiDtos.AuditAssistantDecisionApplyRequest request) {
        ensureAdmin(currentUser);
        AiAgentAuditService.AgentDecisionProposalSnapshot proposal = aiAgentAuditService.requireDecisionProposal(decisionId);
        validateDecisionEntityType(proposal, "PRODUCT");
        validateDecisionNotExecuted(proposal, currentUser, request);
        String confirmedAction = normalizeProductAction(request.getConfirmedAction());
        validateConfirmedAction(proposal, confirmedAction, currentUser, request);
        validateDecisionExecutable(proposal, currentUser, request);
        String appliedNote = resolveAppliedNote(request.getFinalNote(), proposal.suggestedNote());

        AdminDtos.AuditRequest auditRequest = new AdminDtos.AuditRequest();
        auditRequest.setApproved("APPROVE".equals(proposal.recommendedAction()));
        auditRequest.setAuditComment(appliedNote);

        try {
            ProductDtos.ProductDetail detail = productService.auditProduct(proposal.targetId(), auditRequest, currentUser);
            aiAgentAuditService.recordDecisionExecuted(
                proposal.decisionId(),
                proposal.assistantName(),
                proposal.entityType(),
                proposal.targetId(),
                proposal.targetStatus(),
                proposal.agentRunId(),
                currentUser.getUserId(),
                currentUser.getUsername(),
                confirmedAction,
                appliedNote,
                detail.status()
            );
            return new AiDtos.AuditAssistantDecisionExecutionResponse(
                proposal.entityType(),
                proposal.targetId(),
                proposal.decisionId(),
                proposal.agentRunId(),
                "EXECUTED",
                confirmedAction,
                appliedNote,
                LocalDateTime.now(),
                detail.status(),
                detail,
                null
            );
        } catch (RuntimeException ex) {
            aiAgentAuditService.recordDecisionFailed(
                proposal.decisionId(),
                proposal.assistantName(),
                proposal.entityType(),
                proposal.targetId(),
                proposal.targetStatus(),
                proposal.agentRunId(),
                currentUser.getUserId(),
                currentUser.getUsername(),
                confirmedAction,
                appliedNote,
                ex.getMessage()
            );
            throw ex;
        }
    }

    public AiDtos.AuditAssistantDecisionExecutionResponse applyReportAuditDecision(String decisionId,
                                                                                   UserInfo currentUser,
                                                                                   AiDtos.AuditAssistantDecisionApplyRequest request) {
        ensureAdmin(currentUser);
        AiAgentAuditService.AgentDecisionProposalSnapshot proposal = aiAgentAuditService.requireDecisionProposal(decisionId);
        validateDecisionEntityType(proposal, "REPORT");
        validateDecisionNotExecuted(proposal, currentUser, request);
        String confirmedAction = normalizeReportAction(request.getConfirmedAction());
        validateConfirmedAction(proposal, confirmedAction, currentUser, request);
        validateDecisionExecutable(proposal, currentUser, request);
        String appliedNote = resolveAppliedNote(request.getFinalNote(), proposal.suggestedNote());

        ReportDtos.ReportProcessRequest reportRequest = new ReportDtos.ReportProcessRequest();
        reportRequest.setApproved("APPROVE_REPORT".equals(proposal.recommendedAction()));
        reportRequest.setNote(appliedNote);

        try {
            ReportDtos.ReportView detail = reportService.processReport(proposal.targetId(), reportRequest, currentUser);
            aiAgentAuditService.recordDecisionExecuted(
                proposal.decisionId(),
                proposal.assistantName(),
                proposal.entityType(),
                proposal.targetId(),
                proposal.targetStatus(),
                proposal.agentRunId(),
                currentUser.getUserId(),
                currentUser.getUsername(),
                confirmedAction,
                appliedNote,
                detail.status()
            );
            return new AiDtos.AuditAssistantDecisionExecutionResponse(
                proposal.entityType(),
                proposal.targetId(),
                proposal.decisionId(),
                proposal.agentRunId(),
                "EXECUTED",
                confirmedAction,
                appliedNote,
                LocalDateTime.now(),
                detail.status(),
                null,
                detail
            );
        } catch (RuntimeException ex) {
            aiAgentAuditService.recordDecisionFailed(
                proposal.decisionId(),
                proposal.assistantName(),
                proposal.entityType(),
                proposal.targetId(),
                proposal.targetStatus(),
                proposal.agentRunId(),
                currentUser.getUserId(),
                currentUser.getUsername(),
                confirmedAction,
                appliedNote,
                ex.getMessage()
            );
            throw ex;
        }
    }

    private void ensureAdmin(UserInfo currentUser) {
        if (currentUser == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "请先登录后再使用审核助手");
        }
        if (!StatusValues.ROLE_ADMIN.equals(currentUser.getRole())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "仅管理员可以使用审核助手");
        }
    }

    private ProductAuditContext buildProductContext(ProductDtos.ProductDetail detail, String decisionGoal) {
        UserDtos.UserProfile seller = detail.seller();
        return new ProductAuditContext(
            detail.productId(),
            detail.productName(),
            detail.description(),
            detail.price(),
            detail.status(),
            detail.listingType(),
            detail.category() == null ? null : detail.category().categoryName(),
            detail.auditComment(),
            detail.createTime(),
            detail.hasImage(),
            detail.singleItem(),
            detail.totalQuantity(),
            detail.availableQuantity(),
            seller == null ? null : seller.username(),
            seller == null ? null : seller.rating(),
            seller == null ? null : seller.ratingCount(),
            normalizeText(decisionGoal),
            detail.auditLogs() == null ? List.of() : detail.auditLogs().stream()
                .limit(MAX_AUDIT_LOGS)
                .map(log -> new ProductAuditLogContext(
                    log.actionType(),
                    log.previousStatus(),
                    log.newStatus(),
                    log.commentText(),
                    log.createTime(),
                    log.operatorName()
                ))
                .toList()
        );
    }

    private ReportAuditContext buildReportContext(ReportDtos.ReportView report,
                                                  ProductDtos.ProductDetail product,
                                                  String decisionGoal) {
        UserDtos.UserProfile seller = product.seller();
        return new ReportAuditContext(
            report.reportId(),
            report.reporterName(),
            report.reason(),
            report.reportTime(),
            product.productId(),
            product.productName(),
            product.description(),
            product.price(),
            product.status(),
            product.listingType(),
            product.category() == null ? null : product.category().categoryName(),
            product.auditComment(),
            product.hasImage(),
            seller == null ? report.sellerName() : seller.username(),
            seller == null ? null : seller.rating(),
            seller == null ? null : seller.ratingCount(),
            normalizeText(decisionGoal)
        );
    }

    private AiDtos.AuditAssistantResponse toResponse(String entityType,
                                                     Long targetId,
                                                     AuditAssistantCompletionPayload payload,
                                                     String model,
                                                     String normalizedAction,
                                                     String agentRunId,
                                                     String decisionId,
                                                     boolean canApplyDirectly) {
        return new AiDtos.AuditAssistantResponse(
            entityType,
            fallbackText(payload.summary(), "需要管理员进一步审核"),
            normalizedAction,
            fallbackText(payload.suggestedNote(), fallbackNote(normalizedAction)),
            sanitizeList(payload.decisionReasons()),
            sanitizeList(payload.riskFlags()),
            sanitizeList(payload.missingInformation()),
            true,
            normalizeConfidence(payload.confidence()),
            model,
            trimToNull(agentRunId),
            decisionId,
            "PROPOSED",
            targetId,
            canApplyDirectly
        );
    }

    private String buildProductSystemPrompt() {
        return """
            You are an AI assistant for campus marketplace admins reviewing pending product listings.
            Your job is to recommend whether the admin should approve, reject, or manually review a pending listing.
            You must only use the provided listing data and audit history.
            Do not invent brands, models, authenticity, safety, condition, accessories, or evidence not present in the data.
            Do not automatically execute any action. This is only a recommendation for a human admin.
            Return JSON only, with no Markdown and no extra explanation.
            The output must be a single valid JSON object that can be parsed directly.
            The JSON must contain exactly these fields:
            summary: string
            recommendedAction: one of APPROVE, REJECT, REVIEW_MANUALLY
            suggestedNote: string
            decisionReasons: string[]
            riskFlags: string[]
            missingInformation: string[]
            needsHumanReview: boolean
            confidence: one of high, medium, low
            Write summary, suggestedNote, decisionReasons, riskFlags, and missingInformation in Simplified Chinese.
            Example JSON shape:
            {"summary":"...","recommendedAction":"APPROVE","suggestedNote":"...","decisionReasons":["..."],"riskFlags":["..."],"missingInformation":["..."],"needsHumanReview":true,"confidence":"medium"}
            """;
    }

    private String buildProductUserPrompt(ProductAuditContext context) {
        try {
            return """
                Please evaluate the pending listing below.
                Rules:
                1. Recommend APPROVE only when the listing is reasonably clear, ordinary, and low-risk.
                2. Recommend REJECT when the description is too vague, missing key facts, suspicious, exaggerated, inconsistent, or obviously risky.
                3. Recommend REVIEW_MANUALLY for ambiguous, sensitive, or higher-risk cases.
                4. suggestedNote should be suitable for the seller to read as an audit note.
                5. Keep suggestedNote under 80 Chinese characters.
                6. decisionReasons should explain the recommendation in concise admin-facing Chinese.
                7. If key facts are missing, list them in missingInformation instead of inventing them.

                Listing audit context JSON:
                %s
                """.formatted(toPromptJson(context));
        } catch (JsonProcessingException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "构建审核助手提示词失败");
        }
    }

    private String buildReportSystemPrompt() {
        return """
            You are an AI assistant for campus marketplace admins reviewing pending user reports.
            Your job is to recommend whether the admin should support the report, reject the report, or manually review it.
            You must only use the provided report data and the current product snapshot.
            Do not claim the report is proven unless the provided data clearly supports it.
            Do not promise bans, punishments, refunds, or permanent takedowns.
            Do not automatically execute any action. This is only a recommendation for a human admin.
            Return JSON only, with no Markdown and no extra explanation.
            The output must be a single valid JSON object that can be parsed directly.
            The JSON must contain exactly these fields:
            summary: string
            recommendedAction: one of APPROVE_REPORT, REJECT_REPORT, REVIEW_MANUALLY
            suggestedNote: string
            decisionReasons: string[]
            riskFlags: string[]
            missingInformation: string[]
            needsHumanReview: boolean
            confidence: one of high, medium, low
            Write summary, suggestedNote, decisionReasons, riskFlags, and missingInformation in Simplified Chinese.
            Example JSON shape:
            {"summary":"...","recommendedAction":"APPROVE_REPORT","suggestedNote":"...","decisionReasons":["..."],"riskFlags":["..."],"missingInformation":["..."],"needsHumanReview":true,"confidence":"medium"}
            """;
    }

    private String buildReportUserPrompt(ReportAuditContext context) {
        try {
            return """
                Please evaluate the pending report below.
                Rules:
                1. Recommend APPROVE_REPORT only when the report reason and product snapshot provide a reasonably credible basis for admin action.
                2. Recommend REJECT_REPORT when the current data does not support the complaint or the report reason is too weak.
                3. Recommend REVIEW_MANUALLY for ambiguous, higher-risk, or evidence-sensitive cases.
                4. suggestedNote should be suitable for the visible processing note shown after the admin confirms the decision.
                5. Keep suggestedNote under 80 Chinese characters.
                6. decisionReasons should explain the recommendation in concise admin-facing Chinese.
                7. If evidence is missing, list it in missingInformation instead of fabricating it.

                Report audit context JSON:
                %s
                """.formatted(toPromptJson(context));
        } catch (JsonProcessingException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "构建审核助手提示词失败");
        }
    }

    private String toPromptJson(Object value) throws JsonProcessingException {
        return objectMapper.copy()
            .findAndRegisterModules()
            .writeValueAsString(value);
    }

    private String normalizeProductAction(String action) {
        if (!StringUtils.hasText(action)) {
            return "REVIEW_MANUALLY";
        }
        String normalized = action.trim().toUpperCase();
        return switch (normalized) {
            case "APPROVE", "REJECT", "REVIEW_MANUALLY" -> normalized;
            default -> "REVIEW_MANUALLY";
        };
    }

    private boolean canApplyProductAction(String action) {
        return "APPROVE".equals(action) || "REJECT".equals(action);
    }

    private String normalizeReportAction(String action) {
        if (!StringUtils.hasText(action)) {
            return "REVIEW_MANUALLY";
        }
        String normalized = action.trim().toUpperCase();
        return switch (normalized) {
            case "APPROVE_REPORT", "REJECT_REPORT", "REVIEW_MANUALLY" -> normalized;
            default -> "REVIEW_MANUALLY";
        };
    }

    private boolean canApplyReportAction(String action) {
        return "APPROVE_REPORT".equals(action) || "REJECT_REPORT".equals(action);
    }

    private String fallbackText(String value, String fallback) {
        if (StringUtils.hasText(value)) {
            return value.trim();
        }
        return fallback;
    }

    private List<String> sanitizeList(List<String> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        return values.stream()
            .filter(StringUtils::hasText)
            .map(String::trim)
            .distinct()
            .limit(MAX_LIST_ITEMS)
            .toList();
    }

    private String normalizeConfidence(String confidence) {
        if (!StringUtils.hasText(confidence)) {
            return "medium";
        }
        String normalized = confidence.trim().toLowerCase();
        return switch (normalized) {
            case "high", "medium", "low" -> normalized;
            default -> "medium";
        };
    }

    private String normalizeText(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String resolveAppliedNote(String overrideNote, String suggestedNote) {
        return StringUtils.hasText(overrideNote) ? overrideNote.trim() : trimToNull(suggestedNote);
    }

    private void validateDecisionEntityType(AiAgentAuditService.AgentDecisionProposalSnapshot proposal, String expectedEntityType) {
        if (!expectedEntityType.equalsIgnoreCase(proposal.entityType())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "AI 决策类型与当前执行入口不匹配");
        }
        if (proposal.targetId() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "AI 决策缺少目标对象");
        }
    }

    private void validateDecisionNotExecuted(AiAgentAuditService.AgentDecisionProposalSnapshot proposal,
                                             UserInfo currentUser,
                                             AiDtos.AuditAssistantDecisionApplyRequest request) {
        if (!aiAgentAuditService.hasExecutedDecision(proposal.decisionId())) {
            return;
        }
        recordBlockedDecision(proposal, currentUser, request.getConfirmedAction(), request.getFinalNote(), "该 AI 决策已经执行，不能重复提交");
        throw new ApiException(HttpStatus.CONFLICT, "该 AI 决策已经执行，不能重复提交");
    }

    private void validateConfirmedAction(AiAgentAuditService.AgentDecisionProposalSnapshot proposal,
                                         String confirmedAction,
                                         UserInfo currentUser,
                                         AiDtos.AuditAssistantDecisionApplyRequest request) {
        if (proposal.recommendedAction().equals(confirmedAction)) {
            return;
        }
        recordBlockedDecision(proposal, currentUser, confirmedAction, request.getFinalNote(), "confirmedAction 与 AI 推荐动作不一致");
        throw new ApiException(HttpStatus.BAD_REQUEST, "confirmedAction 与 AI 推荐动作不一致");
    }

    private void validateDecisionExecutable(AiAgentAuditService.AgentDecisionProposalSnapshot proposal,
                                            UserInfo currentUser,
                                            AiDtos.AuditAssistantDecisionApplyRequest request) {
        if (proposal.canApplyDirectly()) {
            return;
        }
        recordBlockedDecision(proposal, currentUser, proposal.recommendedAction(), request.getFinalNote(), "当前 AI 建议需要人工复核，不能直接执行");
        throw new ApiException(HttpStatus.BAD_REQUEST, "当前 AI 建议需要人工复核，不能直接执行");
    }

    private void recordBlockedDecision(AiAgentAuditService.AgentDecisionProposalSnapshot proposal,
                                       UserInfo currentUser,
                                       String appliedAction,
                                       String appliedNote,
                                       String errorMessage) {
        aiAgentAuditService.recordDecisionBlocked(
            proposal.decisionId(),
            proposal.assistantName(),
            proposal.entityType(),
            proposal.targetId(),
            proposal.targetStatus(),
            proposal.agentRunId(),
            currentUser.getUserId(),
            currentUser.getUsername(),
            trimToNull(appliedAction),
            trimToNull(appliedNote),
            errorMessage
        );
    }

    private String fallbackNote(String action) {
        return switch (action) {
            case "APPROVE" -> "商品信息基本完整，建议审核通过。";
            case "REJECT" -> "商品信息仍不完整，请补充后重新提交审核。";
            case "APPROVE_REPORT" -> "举报信息已记录，平台将进一步处理相关商品。";
            case "REJECT_REPORT" -> "当前证据不足，暂不支持该举报结论。";
            default -> "该事项建议管理员进一步人工核查。";
        };
    }

    private record ProductAuditContext(
        Long productId,
        String productName,
        String description,
        BigDecimal price,
        String status,
        String listingType,
        String categoryName,
        String currentAuditComment,
        LocalDateTime createTime,
        boolean hasImage,
        boolean singleItem,
        Integer totalQuantity,
        Integer availableQuantity,
        String sellerName,
        Double sellerRating,
        Long sellerRatingCount,
        String decisionGoal,
        List<ProductAuditLogContext> recentAuditLogs
    ) {
    }

    private record ProductAuditLogContext(
        String actionType,
        String previousStatus,
        String newStatus,
        String commentText,
        LocalDateTime createTime,
        String operatorName
    ) {
    }

    private record ReportAuditContext(
        Long reportId,
        String reporterName,
        String reportReason,
        LocalDateTime reportTime,
        Long productId,
        String productName,
        String productDescription,
        BigDecimal productPrice,
        String productStatus,
        String listingType,
        String categoryName,
        String currentAuditComment,
        boolean hasImage,
        String sellerName,
        Double sellerRating,
        Long sellerRatingCount,
        String decisionGoal
    ) {
    }
}
