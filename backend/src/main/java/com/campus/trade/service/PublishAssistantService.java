package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AiDtos;
import com.campus.trade.model.Category;
import com.campus.trade.model.UserInfo;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class PublishAssistantService {

    private static final int MAX_LIST_ITEMS = 5;

    private final CategoryService categoryService;
    private final DeepSeekChatService deepSeekChatService;
    private final ObjectMapper objectMapper;

    public AiDtos.PublishAssistantResponse generateDraft(UserInfo currentUser, AiDtos.PublishAssistantRequest request) {
        validatePublisher(currentUser);
        Category category = request.getCategoryId() == null ? null : categoryService.requireCategory(request.getCategoryId());
        PublishDraftContext context = buildContext(request, category);

        DeepSeekChatService.JsonCompletion<PublishAssistantCompletionPayload> completion = deepSeekChatService.completeJson(
            "publish-assistant",
            buildSystemPrompt(),
            buildUserPrompt(context),
            PublishAssistantCompletionPayload.class
        );
        PublishAssistantCompletionPayload payload = completion.payload();

        return new AiDtos.PublishAssistantResponse(
            fallbackText(payload.suggestedTitle(), context.productName()),
            fallbackText(payload.suggestedDescription(), context.description()),
            sanitizeList(payload.missingFields()),
            sanitizeList(payload.riskFlags()),
            sanitizeList(payload.improvementTips()),
            Boolean.TRUE.equals(payload.needsHumanReview()),
            normalizeConfidence(payload.confidence()),
            completion.model()
        );
    }

    private void validatePublisher(UserInfo currentUser) {
        if (currentUser == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "请先登录后再使用发布助手");
        }
        if (!StatusValues.ROLE_USER.equals(currentUser.getRole())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "管理员账号不能使用发布助手");
        }
    }

    private PublishDraftContext buildContext(AiDtos.PublishAssistantRequest request, Category category) {
        boolean singleItem = !Boolean.FALSE.equals(request.getSingleItem());
        Integer quantity = singleItem ? 1 : request.getTotalQuantity();
        String listingType = normalizeListingType(request.getListingType());
        return new PublishDraftContext(
            normalizeText(request.getProductName()),
            normalizeText(request.getDescription()),
            request.getPrice(),
            category == null ? null : category.getCategoryName(),
            listingType,
            singleItem,
            quantity,
            Boolean.TRUE.equals(request.getHasImage()),
            buildPolicyTips(listingType)
        );
    }

    private String buildSystemPrompt() {
        return """
            You are a listing assistant for a campus second-hand marketplace.
            Your only job is to polish the user's current listing draft into a clearer title and description.
            Do not invent brands, models, condition, accessories, warranty, delivery promises, or any facts not provided.
            If important facts are missing, put them into missingFields instead of fabricating them.
            Make the result feel more complete and ready to post, not just shorter.
            Return JSON only, with no Markdown and no extra explanation.
            The JSON must contain exactly these fields:
            suggestedTitle: string
            suggestedDescription: string
            missingFields: string[]
            riskFlags: string[]
            improvementTips: string[]
            needsHumanReview: boolean
            confidence: one of high, medium, low
            Write suggestedTitle, suggestedDescription, missingFields, riskFlags, and improvementTips in Simplified Chinese.
            """;
    }

    private String buildUserPrompt(PublishDraftContext context) {
        try {
            return """
                Please generate suggestions from the listing draft below.
                Rules:
                1. Keep the title concise and specific.
                2. Keep the description under 260 Chinese characters.
                3. For sale listings, the description should explicitly mention what the item is, the price, the current condition or state, and a short summary of what is included or what the content is about when the draft provides enough hints.
                4. For wanted listings, focus on what the user wants, the budget, quantity, and acceptable range.
                5. Prefer fuller and more natural wording so the result reads like a postable product blurb, not a keyword list.
                6. If key facts like images, condition, version, accessories, content scope, or trade location are missing, mention them in missingFields.
                7. If the draft is vague, exaggerated, risky, or hard to verify, mention it in riskFlags.
                8. Do not invent item details. If the user did not provide enough information about the exact item, version, contents, or included parts, say that those details are missing.

                Listing draft JSON:
                %s
                """.formatted(objectMapper.writeValueAsString(context));
        } catch (JsonProcessingException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "构建发布助手提示词失败");
        }
    }

    private List<String> buildPolicyTips(String listingType) {
        if (StatusValues.PRODUCT_LISTING_WANTED.equals(listingType)) {
            return List.of(
                "State what you want, your budget, and quantity clearly",
                "Do not invent brand, model, or condition details",
                "Explain acceptable condition, model range, or trade area"
            );
        }
        return List.of(
            "Clarify what the item is, its condition, price, and what is included first",
            "If it is a book or course material, summarize the content scope only when the draft already hints at it",
            "Do not invent claims like brand new, authentic, or official warranty",
            "If images or key details are missing, ask the user to add them"
        );
    }

    private String normalizeListingType(String listingType) {
        if (!StringUtils.hasText(listingType)) {
            return StatusValues.PRODUCT_LISTING_SALE;
        }
        return "WANTED".equalsIgnoreCase(listingType.trim())
            ? StatusValues.PRODUCT_LISTING_WANTED
            : StatusValues.PRODUCT_LISTING_SALE;
    }

    private String fallbackText(String value, String fallback) {
        if (StringUtils.hasText(value)) {
            return value.trim();
        }
        return StringUtils.hasText(fallback) ? fallback.trim() : "";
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

    private String normalizeText(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private record PublishDraftContext(
        String productName,
        String description,
        BigDecimal price,
        String categoryName,
        String listingType,
        boolean singleItem,
        Integer totalQuantity,
        boolean hasImage,
        List<String> policyTips
    ) {
    }
}
