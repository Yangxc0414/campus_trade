package com.campus.trade.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AdminDtos;
import com.campus.trade.dto.AiDtos;
import com.campus.trade.dto.ProductDtos;
import com.campus.trade.model.UserInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class ProductInsightAssistantServiceTest {

    @Mock
    private StatsService statsService;

    @Mock
    private ProductService productService;

    @Mock
    private DeepSeekChatService deepSeekChatService;

    private ProductInsightAssistantService productInsightAssistantService;

    @BeforeEach
    void setUp() {
        productInsightAssistantService = new ProductInsightAssistantService(
            statsService,
            productService,
            deepSeekChatService,
            new ObjectMapper()
        );
    }

    @Test
    void generateSummaryRejectsNonAdminUser() {
        UserInfo user = user(2L, "student", StatusValues.ROLE_USER);
        AiDtos.ProductInsightAssistantRequest request = new AiDtos.ProductInsightAssistantRequest();
        request.setFocusQuestion("哪些商品卖得更快");

        assertThatThrownBy(() -> productInsightAssistantService.generateSummary(user, request))
            .isInstanceOf(ApiException.class)
            .satisfies(error -> {
                ApiException apiException = (ApiException) error;
                assertThat(apiException.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
            });
    }

    @Test
    void generateSummaryBuildsResponseFromDeepSeekPayload() {
        UserInfo admin = user(1L, "admin", StatusValues.ROLE_ADMIN);
        AiDtos.ProductInsightAssistantRequest request = new AiDtos.ProductInsightAssistantRequest();
        request.setFocusQuestion("哪些商品更畅销，哪些需要尽快处理");

        when(statsService.dashboard()).thenReturn(new AdminDtos.DashboardView(
            32L,
            18L,
            2L,
            11L,
            1L,
            new BigDecimal("2869.50")
        ));
        when(statsService.hotProducts()).thenReturn(List.of(
            new AdminDtos.RankingItem(11L, "二手机械键盘", null, 7L),
            new AdminDtos.RankingItem(12L, "考研数学资料", null, 5L)
        ));
        when(statsService.categorySales()).thenReturn(List.of(
            new AdminDtos.RankingItem(3L, "数码", null, 10L),
            new AdminDtos.RankingItem(4L, "教材", null, 6L)
        ));
        when(productService.adminProducts(null, null, null, "createTime", "desc")).thenReturn(List.of(
            new ProductDtos.ProductCard(
                21L,
                "闲置台灯",
                "宿舍台灯",
                new BigDecimal("35.00"),
                StatusValues.PRODUCT_ON_SALE,
                StatusValues.PRODUCT_LISTING_SALE,
                LocalDateTime.now().minusDays(12),
                null,
                5L,
                "宿舍生活",
                2L,
                "sellerA",
                4.8,
                10L,
                false,
                false,
                5,
                0,
                0,
                5
            )
        ));
        when(deepSeekChatService.completeJson(anyString(), anyString(), anyString(), eq(ProductInsightAssistantCompletionPayload.class)))
            .thenReturn(new DeepSeekChatService.JsonCompletion<>(
                new ProductInsightAssistantCompletionPayload(
                    "数码和教材类商品成交更活跃，宿舍生活类部分库存周转偏慢。",
                    "当前成交集中在少数头部商品，长尾商品存在明显积压。",
                    List.of("二手机械键盘成交 7 件，属于当前头部热销商品。"),
                    List.of("闲置台灯上架 12 天仍 0 成交，库存压力较高。"),
                    List.of("数码类销量领先，教材类需求也比较稳定。"),
                    List.of("优先复核滞销商品的标题、价格和图片质量。"),
                    List.of("当前为累计销量快照，不能完全代表短期波动。"),
                    true,
                    "high"
                ),
                "deepseek-chat"
            ));

        AiDtos.ProductInsightAssistantResponse response = productInsightAssistantService.generateSummary(admin, request);

        assertThat(response.summary()).contains("成交更活跃");
        assertThat(response.hotSignals()).contains("二手机械键盘成交 7 件，属于当前头部热销商品。");
        assertThat(response.slowSignals()).contains("闲置台灯上架 12 天仍 0 成交，库存压力较高。");
        assertThat(response.categorySignals()).contains("数码类销量领先，教材类需求也比较稳定。");
        assertThat(response.actionSuggestions()).contains("优先复核滞销商品的标题、价格和图片质量。");
        assertThat(response.model()).isEqualTo("deepseek-chat");
        assertThat(response.generatedAt()).isNotNull();
        assertThat(response.dataScope()).contains("不会自动改动任何业务数据");
    }

    private UserInfo user(Long userId, String username, String role) {
        return UserInfo.builder()
            .userId(userId)
            .username(username)
            .role(role)
            .build();
    }
}
