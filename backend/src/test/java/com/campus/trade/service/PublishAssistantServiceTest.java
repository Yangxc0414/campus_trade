package com.campus.trade.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AiDtos;
import com.campus.trade.model.Category;
import com.campus.trade.model.UserInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class PublishAssistantServiceTest {

    @Mock
    private CategoryService categoryService;

    @Mock
    private DeepSeekChatService deepSeekChatService;

    private PublishAssistantService publishAssistantService;

    @BeforeEach
    void setUp() {
        publishAssistantService = new PublishAssistantService(
            categoryService,
            deepSeekChatService,
            new ObjectMapper()
        );
    }

    @Test
    void generateDraftRejectsAdminUser() {
        UserInfo admin = UserInfo.builder()
            .userId(1L)
            .username("admin")
            .role(StatusValues.ROLE_ADMIN)
            .build();

        assertThatThrownBy(() -> publishAssistantService.generateDraft(admin, new AiDtos.PublishAssistantRequest()))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException apiException = (ApiException) error;
                assertThat(apiException.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                assertThat(apiException.getMessage()).contains("管理员");
            });
    }

    @Test
    void generateDraftUsesDeepSeekResponseAndSanitizesLists() {
        UserInfo seller = UserInfo.builder()
            .userId(8L)
            .username("seller")
            .role(StatusValues.ROLE_USER)
            .build();
        Category category = Category.builder()
            .categoryId(5L)
            .categoryName("Books")
            .build();
        AiDtos.PublishAssistantRequest request = new AiDtos.PublishAssistantRequest();
        request.setProductName("Calculus textbook");
        request.setDescription("Almost new");
        request.setPrice(new BigDecimal("25.00"));
        request.setCategoryId(category.getCategoryId());
        request.setListingType(StatusValues.PRODUCT_LISTING_SALE);
        request.setSingleItem(Boolean.TRUE);
        request.setHasImage(Boolean.FALSE);

        when(categoryService.requireCategory(category.getCategoryId())).thenReturn(category);
        when(deepSeekChatService.completeJson(any(), any(), any(), eq(PublishAssistantCompletionPayload.class)))
            .thenReturn(new DeepSeekChatService.JsonCompletion<>(
                new PublishAssistantCompletionPayload(
                    "Calculus textbook, lightly used",
                    "In good condition and suitable for first-year calculus courses. Can trade on campus.",
                    List.of("Trade location", "Trade location", "Accessories"),
                    List.of("No product image yet", "No product image yet"),
                    List.of("Add cover photo and table of contents", "Clarify whether notes are included"),
                    Boolean.FALSE,
                    "high"
                ),
                "deepseek-chat"
            ));

        AiDtos.PublishAssistantResponse response = publishAssistantService.generateDraft(seller, request);

        assertThat(response.suggestedTitle()).isEqualTo("Calculus textbook, lightly used");
        assertThat(response.suggestedDescription()).contains("trade on campus");
        assertThat(response.missingFields()).containsExactly("Trade location", "Accessories");
        assertThat(response.riskFlags()).containsExactly("No product image yet");
        assertThat(response.improvementTips()).containsExactly(
            "Add cover photo and table of contents",
            "Clarify whether notes are included"
        );
        assertThat(response.needsHumanReview()).isFalse();
        assertThat(response.confidence()).isEqualTo("high");
        assertThat(response.model()).isEqualTo("deepseek-chat");
    }
}
