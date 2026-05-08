package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AiDtos;
import com.campus.trade.dto.UserDtos;
import com.campus.trade.model.UserInfo;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class SellerInsightAssistantService {

    private static final int MAX_LIST_ITEMS = 6;
    private static final int SELLER_LIMIT = 8;

    private final UserService userService;
    private final DeepSeekChatService deepSeekChatService;
    private final ObjectMapper objectMapper;

    public AiDtos.SellerInsightAssistantResponse generateSummary(UserInfo currentUser, AiDtos.SellerInsightAssistantRequest request) {
        ensureAdmin(currentUser);

        LocalDateTime generatedAt = LocalDateTime.now();
        SellerInsightContext context = buildContext(request, generatedAt);
        if (context.analyzedSellerCount() == 0L) {
            return emptyResponse(context, generatedAt);
        }

        DeepSeekChatService.JsonCompletion<SellerInsightAssistantCompletionPayload> completion = deepSeekChatService.completeJson(
            "seller-insight-assistant",
            buildSystemPrompt(),
            buildUserPrompt(context),
            SellerInsightAssistantCompletionPayload.class
        );
        SellerInsightAssistantCompletionPayload payload = completion.payload();

        return new AiDtos.SellerInsightAssistantResponse(
            buildDataScope(context),
            generatedAt,
            context.matchedUserCount(),
            context.analyzedSellerCount(),
            context.highTrustSellerCount(),
            context.riskSellerCount(),
            context.sampleLimitedSellerCount(),
            fallbackText(payload == null ? null : payload.summary(), defaultSummary(context)),
            fallbackText(payload == null ? null : payload.reputationPulse(), defaultPulse(context)),
            preferList(payload == null ? null : payload.strongSignals(), defaultStrongSignals(context)),
            preferList(payload == null ? null : payload.riskSignals(), defaultRiskSignals(context)),
            preferList(payload == null ? null : payload.sampleSignals(), defaultSampleSignals(context)),
            context.trustedSellers().stream().limit(MAX_LIST_ITEMS).map(this::toTarget).toList(),
            context.riskSellers().stream().limit(MAX_LIST_ITEMS).map(this::toTarget).toList(),
            context.sampleLimitedSellers().stream().limit(MAX_LIST_ITEMS).map(this::toTarget).toList(),
            preferList(payload == null ? null : payload.actionSuggestions(), defaultActionSuggestions(context)),
            preferList(payload == null ? null : payload.riskFlags(), defaultRiskFlags(context)),
            true,
            normalizeConfidence(payload == null ? null : payload.confidence()),
            completion.model()
        );
    }

    private void ensureAdmin(UserInfo currentUser) {
        if (currentUser == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "请先登录后再使用卖家画像分析助手");
        }
        if (!StatusValues.ROLE_ADMIN.equals(currentUser.getRole())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "仅管理员可以使用卖家画像分析助手");
        }
    }

    private SellerInsightContext buildContext(AiDtos.SellerInsightAssistantRequest request, LocalDateTime generatedAt) {
        LocalDateTime startTime = request == null ? null : request.getStartTime();
        LocalDateTime endTime = request == null ? null : request.getEndTime();
        List<UserDtos.UserProfile> matchedProfiles = userService.listUsers(
            normalizeText(request == null ? null : request.getKeyword()),
            normalizeRoleFilter(request == null ? null : request.getRole()),
            normalizeText(request == null ? null : request.getSortBy()),
            normalizeText(request == null ? null : request.getSortDir()),
            startTime,
            endTime
        );

        List<UserDtos.UserProfile> userProfiles = matchedProfiles.stream()
            .filter(profile -> StatusValues.ROLE_USER.equals(profile.role()))
            .toList();
        List<UserDtos.UserProfile> analyzedSellers = userProfiles.stream()
            .filter(this::hasSellerSignals)
            .toList();

        long highTrustCount = analyzedSellers.stream()
            .filter(profile -> "高信誉卖家".equals(profile.reputation().profileLevel()))
            .count();
        long riskCount = analyzedSellers.stream()
            .filter(profile -> isRiskSeller(profile.reputation()))
            .count();
        long sampleLimitedCount = analyzedSellers.stream()
            .filter(profile -> "low".equals(profile.reputation().evidenceLevel()))
            .count();

        Comparator<UserDtos.UserProfile> trustComparator = Comparator
            .comparingInt((UserDtos.UserProfile profile) -> profile.reputation().trustScore())
            .reversed()
            .thenComparing(profile -> safeLong(profile.ratingCount()), Comparator.reverseOrder())
            .thenComparing(profile -> safeLong(profile.reputation().sellerOrderCount()), Comparator.reverseOrder())
            .thenComparing(UserDtos.UserProfile::username, String.CASE_INSENSITIVE_ORDER);
        Comparator<UserDtos.UserProfile> riskComparator = Comparator
            .comparingDouble((UserDtos.UserProfile profile) -> safeDouble(profile.reputation().reportRate()))
            .reversed()
            .thenComparing(profile -> safeDouble(profile.reputation().cancellationRate()), Comparator.reverseOrder())
            .thenComparing(profile -> safeDouble(profile.reputation().lowRatingReviewRate()), Comparator.reverseOrder())
            .thenComparing(profile -> profile.reputation().trustScore())
            .thenComparing(UserDtos.UserProfile::username, String.CASE_INSENSITIVE_ORDER);
        Comparator<UserDtos.UserProfile> sampleComparator = Comparator
            .comparingLong((UserDtos.UserProfile profile) -> profile.reputation().publishedProductCount())
            .reversed()
            .thenComparing(profile -> profile.reputation().sellerOrderCount(), Comparator.reverseOrder())
            .thenComparing(profile -> safeLong(profile.ratingCount()), Comparator.reverseOrder())
            .thenComparing(UserDtos.UserProfile::username, String.CASE_INSENSITIVE_ORDER);

        return new SellerInsightContext(
            generatedAt,
            normalizeText(request == null ? null : request.getFocusQuestion()),
            normalizeText(request == null ? null : request.getKeyword()),
            normalizeRoleFilter(request == null ? null : request.getRole()),
            startTime,
            endTime,
            matchedProfiles.size(),
            analyzedSellers.size(),
            highTrustCount,
            riskCount,
            sampleLimitedCount,
            analyzedSellers.stream()
                .filter(profile -> profile.reputation().trustScore() >= 68 || "高信誉卖家".equals(profile.reputation().profileLevel()) || "稳定卖家".equals(profile.reputation().profileLevel()))
                .sorted(trustComparator)
                .limit(SELLER_LIMIT)
                .map(this::toSignal)
                .toList(),
            analyzedSellers.stream()
                .filter(profile -> isRiskSeller(profile.reputation()))
                .sorted(riskComparator)
                .limit(SELLER_LIMIT)
                .map(this::toSignal)
                .toList(),
            analyzedSellers.stream()
                .filter(profile -> "low".equals(profile.reputation().evidenceLevel()))
                .sorted(sampleComparator)
                .limit(SELLER_LIMIT)
                .map(this::toSignal)
                .toList()
        );
    }

    private AiDtos.SellerInsightAssistantResponse emptyResponse(SellerInsightContext context, LocalDateTime generatedAt) {
        return new AiDtos.SellerInsightAssistantResponse(
            buildDataScope(context),
            generatedAt,
            context.matchedUserCount(),
            0L,
            0L,
            0L,
            0L,
            "当前筛选结果中还没有足够的普通用户卖家样本，暂时不适合生成卖家画像总结。",
            "可以先放宽关键词或时间范围，或确认当前筛选是否主要落在普通用户卖家上。",
            List.of(),
            List.of(),
            List.of("当前结果为空，或仅包含没有发布、订单、评价信号的账号。"),
            List.of(),
            List.of(),
            List.of(),
            List.of("先通过用户筛选定位到有发布、成交或评价记录的普通用户，再生成画像分析。"),
            List.of("卖家画像分析只针对普通用户卖家，不会分析管理员账号。"),
            true,
            "low",
            "rule-based"
        );
    }

    private SellerSignal toSignal(UserDtos.UserProfile profile) {
        UserDtos.ReputationSummary reputation = profile.reputation();
        return new SellerSignal(
            profile.userId(),
            profile.username(),
            reputation.trustScore(),
            reputation.profileLevel(),
            reputation.evidenceLevel(),
            profile.rating(),
            safeLong(profile.ratingCount()),
            reputation.sellerOrderCount(),
            reputation.completedTradeCount(),
            reputation.publishedProductCount(),
            reputation.onSaleProductCount(),
            reputation.approvedReportedProductCount(),
            safeDouble(reputation.completionRate()),
            safeDouble(reputation.cancellationRate()),
            safeDouble(reputation.reportRate()),
            fallbackText(reputation.summaryText(), "")
        );
    }

    private AiDtos.SellerInsightTarget toTarget(SellerSignal signal) {
        return new AiDtos.SellerInsightTarget(
            signal.userId(),
            signal.username(),
            signal.profileLevel(),
            signal.evidenceLevel(),
            signal.trustScore(),
            signal.sellerOrderCount(),
            signal.publishedProductCount(),
            signal.approvedReportedProductCount()
        );
    }

    private boolean hasSellerSignals(UserDtos.UserProfile profile) {
        if (profile == null || profile.reputation() == null) {
            return false;
        }
        UserDtos.ReputationSummary reputation = profile.reputation();
        return reputation.publishedProductCount() > 0
            || reputation.sellerOrderCount() > 0
            || safeLong(profile.ratingCount()) > 0L;
    }

    private boolean isRiskSeller(UserDtos.ReputationSummary reputation) {
        if (reputation == null) {
            return false;
        }
        return "需重点关注".equals(reputation.profileLevel())
            || safeDouble(reputation.reportRate()) >= 0.10d
            || safeDouble(reputation.cancellationRate()) >= 0.25d
            || safeDouble(reputation.lowRatingReviewRate()) >= 0.20d
            || (!"low".equals(reputation.evidenceLevel()) && reputation.trustScore() < 55);
    }

    private String buildSystemPrompt() {
        return """
            You are a seller reputation analysis assistant for campus marketplace admins.
            Your job is to summarize the current seller portrait snapshot for a filtered set of users.
            You must only use the provided structured data and must not invent identities, fraud labels, transaction facts, complaints, or future outcomes.
            Do not suggest automatic bans, role changes, or any automatic business execution.
            All actionSuggestions must be human-reviewed admin follow-up suggestions only.
            Return JSON only, with no Markdown and no extra explanation.
            The JSON must contain exactly these fields:
            summary: string
            reputationPulse: string
            strongSignals: string[]
            riskSignals: string[]
            sampleSignals: string[]
            actionSuggestions: string[]
            riskFlags: string[]
            needsHumanReview: boolean
            confidence: one of high, medium, low
            Write all strings in Simplified Chinese.
            """;
    }

    private String buildUserPrompt(SellerInsightContext context) {
        try {
            return """
                Please analyze the seller reputation snapshot below.
                Rules:
                1. summary should directly answer which sellers or structures look stronger, which need attention, and how complete the evidence is.
                2. reputationPulse should summarize the current seller-side trust situation in 1-2 Chinese sentences.
                3. strongSignals should point out concrete high-trust or stable seller signals from the provided list.
                4. riskSignals should point out concrete sellers or patterns that deserve admin follow-up.
                5. sampleSignals should explain where seller evidence is still thin and why admin should stay cautious.
                6. actionSuggestions must be manual admin actions such as reviewing recent complaints, checking listing quality, prompting more real reviews, or verifying risky sellers.
                7. If the current filter is narrow, contains few sellers, or excludes normal seller samples, mention that in riskFlags.
                8. If focusQuestion is present, address it explicitly in summary or actionSuggestions.

                Seller insight context JSON:
                %s
                """.formatted(toPromptJson(context));
        } catch (JsonProcessingException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "构建卖家画像分析助手提示词失败");
        }
    }

    private String toPromptJson(Object value) throws JsonProcessingException {
        return objectMapper.copy()
            .findAndRegisterModules()
            .writeValueAsString(value);
    }

    private String buildDataScope(SellerInsightContext context) {
        return "基于当前用户筛选结果中的普通用户卖家画像快照生成，仅供管理员人工判断，不会自动修改用户角色、信誉等级或任何业务状态。";
    }

    private String defaultSummary(SellerInsightContext context) {
        return "当前筛选到 " + context.analyzedSellerCount() + " 个有卖家行为信号的普通用户，可重点区分高信誉卖家、需关注卖家和样本仍偏少的新卖家。";
    }

    private String defaultPulse(SellerInsightContext context) {
        return "当前卖家画像整体以结构化评分为基础，管理员更适合先看高风险信号和样本不足区域，再决定是否人工复核具体账号。";
    }

    private List<String> defaultStrongSignals(SellerInsightContext context) {
        return context.trustedSellers().stream()
            .limit(MAX_LIST_ITEMS)
            .map(signal -> signal.username() + " 当前信誉分 " + signal.trustScore()
                + "，画像为“" + signal.profileLevel() + "”，相关卖家订单 " + signal.sellerOrderCount()
                + " 单，完成率约 " + percentText(signal.completionRate()) + "。")
            .toList();
    }

    private List<String> defaultRiskSignals(SellerInsightContext context) {
        return context.riskSellers().stream()
            .limit(MAX_LIST_ITEMS)
            .map(signal -> signal.username() + " 当前画像为“" + signal.profileLevel() + "”，取消率约 "
                + percentText(signal.cancellationRate()) + "，成立举报率约 " + percentText(signal.reportRate())
                + "，建议优先人工复核。")
            .toList();
    }

    private List<String> defaultSampleSignals(SellerInsightContext context) {
        return context.sampleLimitedSellers().stream()
            .limit(MAX_LIST_ITEMS)
            .map(signal -> signal.username() + " 当前画像证据等级为 " + signal.evidenceLevel()
                + "，已有发布 " + signal.publishedProductCount() + " 条、相关卖家订单 " + signal.sellerOrderCount()
                + " 单，样本仍偏少。")
            .toList();
    }

    private List<String> defaultActionSuggestions(SellerInsightContext context) {
        List<String> suggestions = new ArrayList<>();
        if (context.riskSellerCount() > 0L) {
            suggestions.add("先人工复核“需重点关注”卖家的最近商品、举报处理记录和取消订单原因。");
        }
        if (context.sampleLimitedSellerCount() > 0L) {
            suggestions.add("对样本偏少的新卖家，优先结合最近发布质量、聊天记录和后续真实评价继续观察。");
        }
        if (context.highTrustSellerCount() > 0L) {
            suggestions.add("可把高信誉卖家作为正向样本，反向检查哪些发布规范和履约习惯值得推广。");
        }
        if (suggestions.isEmpty()) {
            suggestions.add("当前先扩大筛选范围，优先锁定有真实发布、订单或评价记录的普通用户卖家。");
        }
        return suggestions;
    }

    private List<String> defaultRiskFlags(SellerInsightContext context) {
        List<String> flags = new ArrayList<>();
        if (context.matchedUserCount() <= 3L) {
            flags.add("当前筛选结果较少，卖家画像总结更适合作为线索，不宜单独下结论。");
        }
        if (context.sampleLimitedSellerCount() > 0L) {
            flags.add("当前存在样本偏少的卖家，画像稳定性会低于成熟卖家。");
        }
        if (StatusValues.ROLE_ADMIN.equals(context.roleFilter())) {
            flags.add("当前筛选角色是管理员账号，普通用户卖家样本可能为空或明显不足。");
        }
        if (flags.isEmpty()) {
            flags.add("卖家画像来自订单、评价和举报快照，仍需结合具体商品和近期对话人工判断。");
        }
        return flags;
    }

    private String normalizeRoleFilter(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        if ("全部".equals(value.trim()) || "ALL".equals(normalized)) {
            return null;
        }
        return normalized;
    }

    private String normalizeConfidence(String confidence) {
        if (!StringUtils.hasText(confidence)) {
            return "medium";
        }
        String normalized = confidence.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "high", "medium", "low" -> normalized;
            default -> "medium";
        };
    }

    private String normalizeText(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String fallbackText(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim() : fallback;
    }

    private List<String> preferList(List<String> generated, List<String> fallback) {
        List<String> cleaned = sanitizeList(generated);
        return cleaned.isEmpty() ? sanitizeList(fallback) : cleaned;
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

    private long safeLong(Long value) {
        return value == null ? 0L : value;
    }

    private double safeDouble(Double value) {
        return value == null ? 0.0d : value;
    }

    private String percentText(double value) {
        return Math.round(Math.max(0.0d, Math.min(value, 1.0d)) * 100.0d) + "%";
    }

    private record SellerInsightContext(
        LocalDateTime generatedAt,
        String focusQuestion,
        String keyword,
        String roleFilter,
        LocalDateTime startTime,
        LocalDateTime endTime,
        long matchedUserCount,
        long analyzedSellerCount,
        long highTrustSellerCount,
        long riskSellerCount,
        long sampleLimitedSellerCount,
        List<SellerSignal> trustedSellers,
        List<SellerSignal> riskSellers,
        List<SellerSignal> sampleLimitedSellers
    ) {
    }

    private record SellerSignal(
        Long userId,
        String username,
        int trustScore,
        String profileLevel,
        String evidenceLevel,
        Double rating,
        long ratingCount,
        long sellerOrderCount,
        long completedTradeCount,
        long publishedProductCount,
        long onSaleProductCount,
        long approvedReportedProductCount,
        double completionRate,
        double cancellationRate,
        double reportRate,
        String summaryText
    ) {
    }
}
