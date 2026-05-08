package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AdminDtos;
import com.campus.trade.dto.AiDtos;
import com.campus.trade.dto.ProductDtos;
import com.campus.trade.model.UserInfo;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class ProductInsightAssistantService {

    private static final int MAX_LIST_ITEMS = 6;
    private static final int HOT_PRODUCT_LIMIT = 8;
    private static final int CATEGORY_LIMIT = 6;
    private static final int SLOW_PRODUCT_LIMIT = 8;

    private final StatsService statsService;
    private final ProductService productService;
    private final DeepSeekChatService deepSeekChatService;
    private final ObjectMapper objectMapper;

    public AiDtos.ProductInsightAssistantResponse generateSummary(UserInfo currentUser, AiDtos.ProductInsightAssistantRequest request) {
        ensureAdmin(currentUser);

        LocalDateTime generatedAt = LocalDateTime.now();
        ProductInsightContext context = buildContext(request, generatedAt);
        DeepSeekChatService.JsonCompletion<ProductInsightAssistantCompletionPayload> completion = deepSeekChatService.completeJson(
            "product-insight-assistant",
            buildSystemPrompt(),
            buildUserPrompt(context),
            ProductInsightAssistantCompletionPayload.class
        );
        ProductInsightAssistantCompletionPayload payload = completion.payload();

        return new AiDtos.ProductInsightAssistantResponse(
            "基于当前累计订单、在售库存、上架时长和分类销量快照生成，仅供管理员人工判断，不会自动改动任何业务数据。",
            generatedAt,
            fallbackText(payload.summary(), "当前商品销售节奏需要结合排行榜和库存积压继续人工复核。"),
            fallbackText(payload.marketPulse(), "平台存在可供分析的基础交易信号，但仍建议结合近期活动和人工经验判断。"),
            sanitizeList(payload.hotSignals()),
            sanitizeList(payload.slowSignals()),
            sanitizeList(payload.categorySignals()),
            sanitizeList(payload.actionSuggestions()),
            sanitizeList(payload.riskFlags()),
            true,
            normalizeConfidence(payload.confidence()),
            completion.model()
        );
    }

    private void ensureAdmin(UserInfo currentUser) {
        if (currentUser == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "请先登录后再使用商品分析助手");
        }
        if (!StatusValues.ROLE_ADMIN.equals(currentUser.getRole())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "仅管理员可以使用商品分析助手");
        }
    }

    private ProductInsightContext buildContext(AiDtos.ProductInsightAssistantRequest request, LocalDateTime generatedAt) {
        List<AdminDtos.RankingItem> hotProducts = statsService.hotProducts().stream()
            .limit(HOT_PRODUCT_LIMIT)
            .toList();
        List<AdminDtos.RankingItem> categorySales = statsService.categorySales().stream()
            .limit(CATEGORY_LIMIT)
            .toList();
        List<ProductDtos.ProductCard> products = productService.adminProducts(null, null, null, "createTime", "desc");

        return new ProductInsightContext(
            generatedAt,
            statsService.dashboard(),
            hotProducts.stream()
                .map(item -> new HotProductSignal(item.id(), item.name(), quantity(item.count())))
                .toList(),
            buildSlowMovingProducts(products, generatedAt),
            categorySales.stream()
                .map(item -> new CategorySignal(item.id(), item.name(), quantity(item.count())))
                .toList(),
            normalizeText(request == null ? null : request.getFocusQuestion()),
            products.stream()
                .filter(product -> StatusValues.PRODUCT_LISTING_SALE.equals(product.listingType()))
                .count()
        );
    }

    private List<SlowMovingProductSignal> buildSlowMovingProducts(List<ProductDtos.ProductCard> products, LocalDateTime generatedAt) {
        return products.stream()
            .filter(product -> StatusValues.PRODUCT_LISTING_SALE.equals(product.listingType()))
            .filter(product -> StatusValues.PRODUCT_ON_SALE.equals(product.status()))
            .filter(product -> quantity(product.availableQuantity()) > 0)
            .map(product -> {
                int totalQuantity = Math.max(quantity(product.totalQuantity()), 1);
                int soldQuantity = quantity(product.soldQuantity());
                int availableQuantity = quantity(product.availableQuantity());
                long daysOnShelf = product.createTime() == null ? 0 : Math.max(ChronoUnit.DAYS.between(product.createTime(), generatedAt), 0);
                int sellThroughPercent = (int) Math.round((soldQuantity * 100.0d) / totalQuantity);
                int inventoryPressurePercent = (int) Math.round((availableQuantity * 100.0d) / totalQuantity);
                return new SlowMovingProductSignal(
                    product.productId(),
                    product.productName(),
                    product.categoryName(),
                    product.price(),
                    soldQuantity,
                    totalQuantity,
                    availableQuantity,
                    daysOnShelf,
                    sellThroughPercent,
                    inventoryPressurePercent
                );
            })
            .filter(signal -> signal.daysOnShelf() >= 3 || signal.soldQuantity() == 0 || signal.sellThroughPercent() <= 40)
            .sorted(Comparator
                .comparing(SlowMovingProductSignal::soldQuantity)
                .thenComparing(SlowMovingProductSignal::sellThroughPercent)
                .thenComparing(SlowMovingProductSignal::daysOnShelf, Comparator.reverseOrder())
                .thenComparing(SlowMovingProductSignal::availableQuantity, Comparator.reverseOrder()))
            .limit(SLOW_PRODUCT_LIMIT)
            .toList();
    }

    private String buildSystemPrompt() {
        return """
            You are a sales and operations analysis assistant for campus marketplace admins.
            Your job is to summarize which products are selling well, which products are moving slowly, and what admin-side follow-up is worth checking.
            You must only use the provided structured metrics and must not invent numbers, causes, campaigns, seasonality, or seller behavior that are not supported by the data.
            Do not propose automatic execution. All actionSuggestions must be human-reviewed operational suggestions.
            Return JSON only, with no Markdown and no extra explanation.
            The JSON must contain exactly these fields:
            summary: string
            marketPulse: string
            hotSignals: string[]
            slowSignals: string[]
            categorySignals: string[]
            actionSuggestions: string[]
            riskFlags: string[]
            needsHumanReview: boolean
            confidence: one of high, medium, low
            Write all strings in Simplified Chinese.
            """;
    }

    private String buildUserPrompt(ProductInsightContext context) {
        try {
            return """
                Please analyze the marketplace product performance snapshot below.
                Rules:
                1. summary should directly answer which products or categories are currently stronger and which are weaker.
                2. marketPulse should summarize the overall market rhythm in 1-2 Chinese sentences.
                3. hotSignals should point out concrete hot-selling products or structures using the provided ranking data.
                4. slowSignals should focus on products with low sell-through, long shelf time, or obvious inventory pressure.
                5. categorySignals should explain category-level concentration or imbalance.
                6. actionSuggestions must be admin-side manual suggestions, such as checking listing quality, refreshing stale inventory, revising category guidance, or reviewing pricing signals.
                7. If the sample size is small, the data is cumulative rather than short-term, or the evidence is incomplete, mention that in riskFlags.
                8. If focusQuestion is present, address it explicitly in summary or actionSuggestions.

                Product insight context JSON:
                %s
                """.formatted(toPromptJson(context));
        } catch (JsonProcessingException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "构建商品分析助手提示词失败");
        }
    }

    private String toPromptJson(Object value) throws JsonProcessingException {
        return objectMapper.copy()
            .findAndRegisterModules()
            .writeValueAsString(value);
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

    private String fallbackText(String value, String fallback) {
        if (StringUtils.hasText(value)) {
            return value.trim();
        }
        return fallback;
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

    private int quantity(Long value) {
        return value == null ? 0 : value.intValue();
    }

    private int quantity(Integer value) {
        return value == null ? 0 : value;
    }

    private record ProductInsightContext(
        LocalDateTime generatedAt,
        com.campus.trade.dto.AdminDtos.DashboardView dashboard,
        List<HotProductSignal> hotProducts,
        List<SlowMovingProductSignal> slowMovingProducts,
        List<CategorySignal> categorySales,
        String focusQuestion,
        long saleListingCount
    ) {
    }

    private record HotProductSignal(
        Long productId,
        String productName,
        int salesCount
    ) {
    }

    private record SlowMovingProductSignal(
        Long productId,
        String productName,
        String categoryName,
        BigDecimal price,
        int soldQuantity,
        int totalQuantity,
        int availableQuantity,
        long daysOnShelf,
        int sellThroughPercent,
        int inventoryPressurePercent
    ) {
    }

    private record CategorySignal(
        Long categoryId,
        String categoryName,
        int salesCount
    ) {
    }
}
