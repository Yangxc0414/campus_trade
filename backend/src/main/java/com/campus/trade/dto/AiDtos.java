package com.campus.trade.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

public final class AiDtos {

    private AiDtos() {
    }

    @Data
    public static class PublishAssistantRequest {
        @Size(max = 100, message = "商品标题不能超过100字")
        private String productName;

        @Size(max = 500, message = "商品描述不能超过500字")
        private String description;

        @DecimalMin(value = "0.01", message = "价格必须大于0")
        private BigDecimal price;

        private Long categoryId;

        private String listingType;

        private Boolean singleItem = Boolean.TRUE;

        @Min(value = 1, message = "商品数量至少为1")
        private Integer totalQuantity;

        private Boolean hasImage = Boolean.FALSE;
    }

    public record PublishAssistantResponse(
        String suggestedTitle,
        String suggestedDescription,
        List<String> missingFields,
        List<String> riskFlags,
        List<String> improvementTips,
        boolean needsHumanReview,
        String confidence,
        String model
    ) {
    }

    @Data
    public static class SupportAssistantRequest {
        @NotNull(message = "conversationId is required")
        private Long conversationId;

        @Size(max = 200, message = "replyGoal must be 200 characters or fewer")
        private String replyGoal;
    }

    public record SupportAssistantResponse(
        String issueSummary,
        String replyDraft,
        List<String> missingInformation,
        List<String> riskFlags,
        boolean needsHumanReview,
        String confidence,
        String model
    ) {
    }

    @Data
    public static class ProductAuditAssistantRequest {
        @NotNull(message = "productId is required")
        private Long productId;

        @Size(max = 200, message = "decisionGoal must be 200 characters or fewer")
        private String decisionGoal;
    }

    @Data
    public static class ReportAuditAssistantRequest {
        @NotNull(message = "reportId is required")
        private Long reportId;

        @Size(max = 200, message = "decisionGoal must be 200 characters or fewer")
        private String decisionGoal;
    }

    public record AuditAssistantResponse(
        String entityType,
        String summary,
        String recommendedAction,
        String suggestedNote,
        List<String> decisionReasons,
        List<String> riskFlags,
        List<String> missingInformation,
        boolean needsHumanReview,
        String confidence,
        String model,
        String agentRunId,
        String decisionId,
        String decisionStatus,
        Long targetId,
        boolean canApplyDirectly
    ) {
    }

    @Data
    public static class AuditAssistantDecisionApplyRequest {
        @NotNull(message = "confirmedAction is required")
        @Size(max = 40, message = "confirmedAction must be 40 characters or fewer")
        private String confirmedAction;

        @Size(max = 200, message = "finalNote must be 200 characters or fewer")
        private String finalNote;
    }

    public record AuditAssistantDecisionExecutionResponse(
        String entityType,
        Long targetId,
        String decisionId,
        String agentRunId,
        String executionStatus,
        String appliedAction,
        String appliedNote,
        LocalDateTime executedAt,
        String resultStatus,
        ProductDtos.ProductDetail product,
        ReportDtos.ReportView report
    ) {
    }

    @Data
    public static class AgentDeskChatRequest {
        private Long sessionId;

        @Size(max = 500, message = "message must be 500 characters or fewer")
        private String message;
    }

    @Data
    public static class AgentDeskSessionNoteRequest {
        @Size(max = 1000, message = "message must be 1000 characters or fewer")
        private String message;
    }

    public record AgentDeskBacklog(
        long pendingProductCount,
        long pendingReportCount,
        long supportUnreadCount,
        long activeNoticeCount,
        long totalUserCount,
        long totalProductCount,
        List<String> highlights
    ) {
    }

    public record AgentDeskTaskCard(
        String taskType,
        Long targetId,
        String title,
        String description,
        String targetPath,
        String status,
        boolean urgent
    ) {
    }

    public record AgentDeskAction(
        String actionType,
        String label,
        Long targetId,
        String decisionId,
        String confirmedAction,
        String applyPath,
        boolean requiresConfirmation,
        String suggestedNote
    ) {
    }

    public record AgentDeskSessionSummary(
        Long sessionId,
        String title,
        LocalDateTime createTime,
        LocalDateTime lastMessageTime,
        String lastMessagePreview,
        String lastMessageRole,
        int messageCount
    ) {
    }

    public record AgentDeskMessageView(
        Long messageId,
        Long sessionId,
        String role,
        String text,
        String intent,
        LocalDateTime createdAt,
        AgentDeskChatResponse payload
    ) {
    }

    public record AgentDeskSessionDetail(
        AgentDeskSessionSummary summary,
        List<AgentDeskMessageView> messages,
        AgentDeskChatResponse latestSnapshot
    ) {
    }

    public record AgentDeskChatResponse(
        Long sessionId,
        String sessionTitle,
        String intent,
        String reply,
        LocalDateTime generatedAt,
        AgentDeskBacklog backlog,
        List<String> suggestedPrompts,
        List<AgentDeskTaskCard> taskCards,
        AuditAssistantResponse auditSuggestion,
        ProductInsightAssistantResponse productInsight,
        SellerInsightAssistantResponse sellerInsight,
        OracleInsightAssistantResponse oracleInsight,
        SupportAssistantResponse supportReply,
        AgentDeskAction action
    ) {
    }

    @Data
    public static class ProductInsightAssistantRequest {
        @Size(max = 200, message = "focusQuestion must be 200 characters or fewer")
        private String focusQuestion;
    }

    @Data
    public static class SellerInsightAssistantRequest {
        @Size(max = 200, message = "focusQuestion must be 200 characters or fewer")
        private String focusQuestion;

        @Size(max = 100, message = "keyword must be 100 characters or fewer")
        private String keyword;

        @Size(max = 20, message = "role must be 20 characters or fewer")
        private String role;

        @Size(max = 40, message = "sortBy must be 40 characters or fewer")
        private String sortBy;

        @Size(max = 10, message = "sortDir must be 10 characters or fewer")
        private String sortDir;

        private LocalDateTime startTime;

        private LocalDateTime endTime;
    }

    public record ProductInsightAssistantResponse(
        String dataScope,
        LocalDateTime generatedAt,
        String summary,
        String marketPulse,
        List<String> hotSignals,
        List<String> slowSignals,
        List<String> categorySignals,
        List<String> actionSuggestions,
        List<String> riskFlags,
        boolean needsHumanReview,
        String confidence,
        String model
    ) {
    }

    public record SellerInsightAssistantResponse(
        String dataScope,
        LocalDateTime generatedAt,
        long matchedUserCount,
        long analyzedSellerCount,
        long highTrustSellerCount,
        long riskSellerCount,
        long sampleLimitedSellerCount,
        String summary,
        String reputationPulse,
        List<String> strongSignals,
        List<String> riskSignals,
        List<String> sampleSignals,
        List<SellerInsightTarget> strongSellerTargets,
        List<SellerInsightTarget> riskSellerTargets,
        List<SellerInsightTarget> sampleSellerTargets,
        List<String> actionSuggestions,
        List<String> riskFlags,
        boolean needsHumanReview,
        String confidence,
        String model
    ) {
    }

    public record SellerInsightTarget(
        Long userId,
        String username,
        String profileLevel,
        String evidenceLevel,
        int trustScore,
        long sellerOrderCount,
        long publishedProductCount,
        long approvedReportedProductCount
    ) {
    }

    @Data
    public static class OracleInsightAssistantRequest {
        @Size(max = 300, message = "question must be 300 characters or fewer")
        private String question;

        @Size(max = 20, message = "scope must be 20 characters or fewer")
        private String scope;

        private LocalDateTime startTime;

        private LocalDateTime endTime;
    }

    public record OracleInsightAssistantResponse(
        String dataScope,
        LocalDateTime generatedAt,
        String question,
        String summary,
        String answer,
        List<String> keyFindings,
        List<String> actionSuggestions,
        List<String> riskFlags,
        List<OracleToolCall> toolCalls,
        List<OracleSourceRef> oracleSources,
        boolean needsHumanReview,
        String confidence,
        String model
    ) {
    }

    public record OracleToolCall(
        String toolName,
        String displayName,
        String purpose,
        long rowCount,
        List<String> oracleObjects
    ) {
    }

    public record OracleSourceRef(
        String objectName,
        String objectType,
        String usage
    ) {
    }
}
