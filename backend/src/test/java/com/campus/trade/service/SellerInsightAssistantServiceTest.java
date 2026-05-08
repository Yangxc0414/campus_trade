package com.campus.trade.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AiDtos;
import com.campus.trade.dto.UserDtos;
import com.campus.trade.model.UserInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class SellerInsightAssistantServiceTest {

    @Mock
    private UserService userService;

    @Mock
    private DeepSeekChatService deepSeekChatService;

    private SellerInsightAssistantService sellerInsightAssistantService;

    @BeforeEach
    void setUp() {
        sellerInsightAssistantService = new SellerInsightAssistantService(
            userService,
            deepSeekChatService,
            new ObjectMapper()
        );
    }

    @Test
    void generateSummaryRejectsNonAdminUser() {
        UserInfo user = user(2L, "student", StatusValues.ROLE_USER);
        AiDtos.SellerInsightAssistantRequest request = new AiDtos.SellerInsightAssistantRequest();
        request.setFocusQuestion("哪些卖家更稳");

        assertThatThrownBy(() -> sellerInsightAssistantService.generateSummary(user, request))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException apiException = (ApiException) error;
                assertThat(apiException.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
            });
    }

    @Test
    void generateSummaryBuildsResponseFromDeepSeekPayload() {
        UserInfo admin = user(1L, "admin", StatusValues.ROLE_ADMIN);
        AiDtos.SellerInsightAssistantRequest request = new AiDtos.SellerInsightAssistantRequest();
        request.setFocusQuestion("哪些卖家更稳定，哪些需要重点看");
        request.setRole("USER");

        when(userService.listUsers(null, "USER", null, null, null, null)).thenReturn(List.of(
            sellerProfile(7L, "seller_high", 88, "高信誉卖家", "high", 4.8, 12L, 10L, 9L, 8L, 3L, 0.9, 0.1, 0.0, "履约较稳"),
            sellerProfile(9L, "seller_risk", 42, "需重点关注", "medium", 3.4, 5L, 8L, 3L, 6L, 4L, 0.375, 0.375, 0.1667, "举报和取消率偏高"),
            sellerProfile(10L, "seller_new", 51, "画像形成中", "low", null, 0L, 2L, 1L, 3L, 2L, 0.5, 0.0, 0.0, "样本还少")
        ));
        when(deepSeekChatService.completeJson(anyString(), anyString(), anyString(), eq(SellerInsightAssistantCompletionPayload.class)))
            .thenReturn(new DeepSeekChatService.JsonCompletion<>(
                new SellerInsightAssistantCompletionPayload(
                    "当前卖家样本里已经出现较稳定的高信誉卖家，但也有少数账号在取消率和举报率上需要重点复核。",
                    "整体卖家侧信誉分层已经出现，高信誉和风险卖家都比较容易被识别，新卖家样本仍偏少。",
                    List.of("seller_high 评分和履约完成率都较稳，属于当前更值得优先信任的卖家。"),
                    List.of("seller_risk 的取消率和举报率偏高，建议优先人工核查近期商品和交易记录。"),
                    List.of("seller_new 目前样本较少，画像仍在形成中。"),
                    List.of("优先复核需重点关注卖家的最近商品、评价和举报处理记录。"),
                    List.of("当前样本量不大，部分判断仍需结合近期聊天和商品细节。"),
                    true,
                    "high"
                ),
                "deepseek-chat"
            ));

        AiDtos.SellerInsightAssistantResponse response = sellerInsightAssistantService.generateSummary(admin, request);

        assertThat(response.summary()).contains("高信誉卖家");
        assertThat(response.reputationPulse()).contains("信誉分层");
        assertThat(response.strongSignals()).contains("seller_high 评分和履约完成率都较稳，属于当前更值得优先信任的卖家。");
        assertThat(response.riskSignals()).contains("seller_risk 的取消率和举报率偏高，建议优先人工核查近期商品和交易记录。");
        assertThat(response.sampleSignals()).contains("seller_new 目前样本较少，画像仍在形成中。");
        assertThat(response.actionSuggestions()).contains("优先复核需重点关注卖家的最近商品、评价和举报处理记录。");
        assertThat(response.model()).isEqualTo("deepseek-chat");
        assertThat(response.analyzedSellerCount()).isEqualTo(3L);
        assertThat(response.highTrustSellerCount()).isEqualTo(1L);
        assertThat(response.riskSellerCount()).isEqualTo(1L);
        assertThat(response.sampleLimitedSellerCount()).isEqualTo(1L);
        assertThat(response.strongSellerTargets()).extracting(AiDtos.SellerInsightTarget::username).contains("seller_high");
        assertThat(response.riskSellerTargets()).extracting(AiDtos.SellerInsightTarget::username).contains("seller_risk");
        assertThat(response.sampleSellerTargets()).extracting(AiDtos.SellerInsightTarget::username).contains("seller_new");
    }

    private UserInfo user(Long userId, String username, String role) {
        return UserInfo.builder()
            .userId(userId)
            .username(username)
            .role(role)
            .build();
    }

    private UserDtos.UserProfile sellerProfile(Long userId,
                                               String username,
                                               int trustScore,
                                               String profileLevel,
                                               String evidenceLevel,
                                               Double rating,
                                               Long ratingCount,
                                               long sellerOrderCount,
                                               long completedTradeCount,
                                               long publishedProductCount,
                                               long onSaleProductCount,
                                               double completionRate,
                                               double cancellationRate,
                                               double reportRate,
                                               String summaryText) {
        UserDtos.ReputationSummary reputation = new UserDtos.ReputationSummary(
            rating,
            ratingCount == null ? 0L : ratingCount,
            rating,
            rating,
            rating,
            ratingCount == null ? 0L : Math.max(ratingCount - 1L, 0L),
            ratingCount == null || ratingCount == 0L ? 0.0 : 0.9,
            0L,
            0.0,
            sellerOrderCount,
            completedTradeCount,
            Math.max(sellerOrderCount - completedTradeCount, 0L),
            completionRate,
            cancellationRate,
            publishedProductCount,
            publishedProductCount,
            0L,
            onSaleProductCount,
            Math.max(publishedProductCount - onSaleProductCount, 0L),
            Math.max(publishedProductCount * 2L, 0L),
            Math.max(completedTradeCount * 2L, 0L),
            publishedProductCount == 0L ? 0.0 : 0.5,
            reportRate > 0 ? 1L : 0L,
            reportRate,
            Math.max(0.0, 1.0 - reportRate),
            trustScore,
            profileLevel,
            evidenceLevel,
            summaryText,
            List.of(),
            List.of(),
            false,
            null
        );
        return new UserDtos.UserProfile(
            userId,
            username,
            username + "@campus.local",
            "13800000000",
            StatusValues.ROLE_USER,
            LocalDateTime.of(2026, 4, 1, 10, 0),
            rating,
            ratingCount,
            reputation
        );
    }
}
