package com.campus.trade.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.UserDtos;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.ProductRepository;
import com.campus.trade.repository.TradeOrderRepository;
import com.campus.trade.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private TradeOrderRepository tradeOrderRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private OracleAnalyticsService oracleAnalyticsService;

    @Mock
    private SellerRatingService sellerRatingService;

    @Mock
    private SellerReputationInsightService sellerReputationInsightService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private SessionService sessionService;

    @InjectMocks
    private UserService userService;

    @Test
    void currentProfileMapsRichSellerReputation() {
        UserInfo seller = user(7L, "seller_books");
        SellerRatingService.SellerRatingSummary summary = richSummary();
        when(userRepository.findById(seller.getUserId())).thenReturn(Optional.of(seller));
        when(sellerRatingService.summaryForSeller(seller.getUserId())).thenReturn(summary);
        when(sellerReputationInsightService.enrich(seller, summary)).thenReturn(
            new SellerReputationInsightService.SellerReputationInsight(
                "AI 认为该卖家履约稳定、评价正向，适合优先参考。",
                List.of("近 12 条评价整体稳定，综合评分 4.8。"),
                List.of(),
                true,
                "deepseek-chat"
            )
        );

        UserDtos.UserProfile profile = userService.currentProfile(seller);

        assertThat(profile.userId()).isEqualTo(7L);
        assertThat(profile.username()).isEqualTo("seller_books");
        assertThat(profile.rating()).isEqualTo(4.8);
        assertThat(profile.ratingCount()).isEqualTo(12L);
        assertThat(profile.reputation()).isNotNull();
        assertThat(profile.reputation().trustScore()).isEqualTo(91);
        assertThat(profile.reputation().profileLevel()).isEqualTo("高信誉卖家");
        assertThat(profile.reputation().evidenceLevel()).isEqualTo("high");
        assertThat(profile.reputation().positiveReviewRate()).isEqualTo(0.9167);
        assertThat(profile.reputation().completionRate()).isEqualTo(0.9);
        assertThat(profile.reputation().summaryText()).isEqualTo("AI 认为该卖家履约稳定、评价正向，适合优先参考。");
        assertThat(profile.reputation().strengths()).contains("近 12 条评价整体稳定，综合评分 4.8。");
        assertThat(profile.reputation().watchouts()).isEmpty();
        assertThat(profile.reputation().aiEnhanced()).isTrue();
        assertThat(profile.reputation().aiModel()).isEqualTo("deepseek-chat");
    }

    @Test
    void currentProfileFallsBackToEmptyReputationWhenSummaryMissing() {
        UserInfo seller = user(11L, "fresh_seller");
        when(userRepository.findById(seller.getUserId())).thenReturn(Optional.of(seller));
        when(sellerRatingService.summaryForSeller(seller.getUserId())).thenReturn(null);
        when(sellerReputationInsightService.enrich(seller, SellerRatingService.SellerRatingSummary.empty()))
            .thenReturn(SellerReputationInsightService.SellerReputationInsight.fromSummary(SellerRatingService.SellerRatingSummary.empty()));

        UserDtos.UserProfile profile = userService.currentProfile(seller);

        assertThat(profile.rating()).isNull();
        assertThat(profile.ratingCount()).isZero();
        assertThat(profile.reputation()).isNotNull();
        assertThat(profile.reputation().profileLevel()).isEqualTo("画像形成中");
        assertThat(profile.reputation().trustScore()).isZero();
        assertThat(profile.reputation().summaryText()).contains("成交和评价样本");
        assertThat(profile.reputation().watchouts()).contains("当前样本较少，建议结合商品详情和沟通情况一起判断。");
        assertThat(profile.reputation().aiEnhanced()).isFalse();
    }

    private UserInfo user(Long userId, String username) {
        return UserInfo.builder()
            .userId(userId)
            .username(username)
            .password("encoded-password")
            .email(username + "@campus.local")
            .phone("13800000000")
            .role(StatusValues.ROLE_USER)
            .registerTime(LocalDateTime.of(2026, 4, 1, 10, 0))
            .build();
    }

    private SellerRatingService.SellerRatingSummary richSummary() {
        return new SellerRatingService.SellerRatingSummary(
            4.8,
            12L,
            4.9,
            4.7,
            4.8,
            11L,
            0.9167,
            0L,
            0.0,
            10L,
            9L,
            1L,
            0.9,
            0.1,
            8L,
            7L,
            1L,
            3L,
            4L,
            15L,
            12L,
            0.8,
            0L,
            0.0,
            1.0,
            91,
            "高信誉卖家",
            "high",
            "当前成交完成率、评价维度和纠纷控制都比较稳定，属于平台内更值得优先信任的一类卖家。",
            List.of("综合评分 4.8，累计 12 条评价。"),
            List.of()
        );
    }
}
