package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.model.UserInfo;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@Slf4j
@RequiredArgsConstructor
public class SellerReputationInsightService {

    private static final int MAX_LIST_ITEMS = 4;
    private static final int MAX_CACHE_ENTRIES = 256;
    private static final Duration CACHE_TTL = Duration.ofMinutes(20);

    private final DeepSeekChatService deepSeekChatService;
    private final ObjectMapper objectMapper;
    private final Map<String, CachedInsight> cache = new ConcurrentHashMap<>();

    public SellerReputationInsight enrich(UserInfo seller, SellerRatingService.SellerRatingSummary summary) {
        SellerReputationInsight fallback = SellerReputationInsight.fromSummary(summary);
        if (seller == null || summary == null || !shouldUseAi(summary)) {
            return fallback;
        }

        Instant now = Instant.now();
        String cacheKey = cacheKey(seller.getUserId(), summary);
        CachedInsight cached = cache.get(cacheKey);
        if (cached != null && cached.expiresAt().isAfter(now)) {
            return cached.insight();
        }

        trimCache(now);

        try {
            DeepSeekChatService.JsonCompletion<SellerReputationInsightCompletionPayload> completion = deepSeekChatService.completeJson(
                "seller-reputation-insight",
                buildSystemPrompt(),
                buildUserPrompt(new SellerReputationInsightContext(
                    seller.getUsername(),
                    summary.profileLevel(),
                    summary.evidenceLevel(),
                    summary.trustScore(),
                    summary.rating(),
                    summary.ratingCount(),
                    summary.positiveReviewRate(),
                    summary.lowRatingReviewRate(),
                    summary.sellerOrderCount(),
                    summary.completedTradeCount(),
                    summary.cancelledOrderCount(),
                    summary.completionRate(),
                    summary.cancellationRate(),
                    summary.publishedProductCount(),
                    summary.saleListingCount(),
                    summary.wantedListingCount(),
                    summary.onSaleProductCount(),
                    summary.soldOutProductCount(),
                    summary.inventorySellThroughRate(),
                    summary.approvedReportedProductCount(),
                    summary.reportRate(),
                    summary.disputeFreeRate(),
                    summary.summaryText(),
                    summary.strengths(),
                    summary.watchouts()
                )),
                SellerReputationInsightCompletionPayload.class
            );

            SellerReputationInsightCompletionPayload payload = completion.payload();
            SellerReputationInsight insight = new SellerReputationInsight(
                fallbackText(payload == null ? null : payload.summaryText(), summary.summaryText()),
                preferGeneratedList(payload == null ? null : payload.strengths(), summary.strengths()),
                preferGeneratedList(payload == null ? null : payload.watchouts(), summary.watchouts()),
                true,
                completion.model()
            );
            cache.put(cacheKey, new CachedInsight(insight, now.plus(CACHE_TTL)));
            return insight;
        } catch (ApiException ex) {
            if (ex.getStatus() != HttpStatus.SERVICE_UNAVAILABLE) {
                log.warn("卖家画像 AI 洞察降级为规则结果 sellerId={} message={}", seller.getUserId(), ex.getMessage());
            }
            return fallback;
        }
    }

    private boolean shouldUseAi(SellerRatingService.SellerRatingSummary summary) {
        long totalSignals = summary.ratingCount() + summary.sellerOrderCount() + summary.publishedProductCount();
        if (totalSignals <= 0) {
            return false;
        }
        return !"low".equals(summary.evidenceLevel())
            || summary.ratingCount() >= 2
            || summary.sellerOrderCount() >= 3
            || summary.approvedReportedProductCount() > 0
            || totalSignals >= 6;
    }

    private String buildSystemPrompt() {
        return """
            You are a seller reputation insight assistant for a campus marketplace.
            Your job is to explain an already-calculated seller reputation snapshot in clearer Chinese.
            You must only use the provided structured metrics and baseline summary.
            Do not invent transactions, brands, categories, complaints, identities, or guarantees.
            Do not change the trustScore, profileLevel, or evidenceLevel. Those are already decided by backend rules.
            Your output is only an explanatory summary and 0-4 concrete strengths and watchouts.
            If evidenceLevel is low, explicitly mention that sample size is limited.
            Return JSON only, with no Markdown and no extra explanation.
            The JSON must contain exactly these fields:
            summaryText: string
            strengths: string[]
            watchouts: string[]
            confidence: one of high, medium, low
            Write all strings in Simplified Chinese.
            """;
    }

    private String buildUserPrompt(SellerReputationInsightContext context) {
        try {
            return """
                Please explain the seller reputation snapshot below.
                Rules:
                1. summaryText should be 1-2 Chinese sentences and must align with the given profileLevel.
                2. strengths should highlight concrete positive signals that are directly supported by the metrics.
                3. watchouts should highlight concrete risks or sample limitations that are directly supported by the metrics.
                4. If there is not enough evidence for strong positive or negative claims, say so plainly.
                5. Do not claim that the seller is absolutely safe, trustworthy, or risky beyond the provided evidence.
                6. Keep the tone suitable for product detail pages and user profile pages.

                Seller reputation context JSON:
                %s
                """.formatted(objectMapper.writeValueAsString(context));
        } catch (JsonProcessingException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "构建卖家画像 AI 提示词失败");
        }
    }

    private String cacheKey(Long sellerId, SellerRatingService.SellerRatingSummary summary) {
        int snapshotHash = Objects.hash(
            summary.rating(),
            summary.ratingCount(),
            summary.positiveReviewRate(),
            summary.lowRatingReviewRate(),
            summary.sellerOrderCount(),
            summary.completedTradeCount(),
            summary.cancelledOrderCount(),
            summary.completionRate(),
            summary.cancellationRate(),
            summary.publishedProductCount(),
            summary.saleListingCount(),
            summary.wantedListingCount(),
            summary.onSaleProductCount(),
            summary.soldOutProductCount(),
            summary.inventorySellThroughRate(),
            summary.approvedReportedProductCount(),
            summary.reportRate(),
            summary.disputeFreeRate(),
            summary.trustScore(),
            summary.profileLevel(),
            summary.evidenceLevel(),
            summary.summaryText(),
            summary.strengths(),
            summary.watchouts()
        );
        return sellerId + ":" + Integer.toHexString(snapshotHash);
    }

    private void trimCache(Instant now) {
        cache.entrySet().removeIf(entry -> entry.getValue().expiresAt().isBefore(now));
        if (cache.size() >= MAX_CACHE_ENTRIES) {
            cache.clear();
        }
    }

    private String fallbackText(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim() : fallback;
    }

    private List<String> preferGeneratedList(List<String> generated, List<String> fallback) {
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

    public record SellerReputationInsight(
        String summaryText,
        List<String> strengths,
        List<String> watchouts,
        boolean aiEnhanced,
        String aiModel
    ) {

        static SellerReputationInsight fromSummary(SellerRatingService.SellerRatingSummary summary) {
            if (summary == null) {
                return new SellerReputationInsight("", List.of(), List.of(), false, null);
            }
            return new SellerReputationInsight(
                summary.summaryText(),
                summary.strengths() == null ? List.of() : List.copyOf(summary.strengths()),
                summary.watchouts() == null ? List.of() : List.copyOf(summary.watchouts()),
                false,
                null
            );
        }
    }

    private record CachedInsight(SellerReputationInsight insight, Instant expiresAt) {
    }

    private record SellerReputationInsightContext(
        String sellerName,
        String profileLevel,
        String evidenceLevel,
        int trustScore,
        Double rating,
        long ratingCount,
        Double positiveReviewRate,
        Double lowRatingReviewRate,
        long sellerOrderCount,
        long completedTradeCount,
        long cancelledOrderCount,
        Double completionRate,
        Double cancellationRate,
        long publishedProductCount,
        long saleListingCount,
        long wantedListingCount,
        long onSaleProductCount,
        long soldOutProductCount,
        Double inventorySellThroughRate,
        long approvedReportedProductCount,
        Double reportRate,
        Double disputeFreeRate,
        String baselineSummaryText,
        List<String> baselineStrengths,
        List<String> baselineWatchouts
    ) {
    }
}
