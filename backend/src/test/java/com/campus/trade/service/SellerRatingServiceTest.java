package com.campus.trade.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.campus.trade.common.StatusValues;
import com.campus.trade.repository.ProductRepository;
import com.campus.trade.repository.ReportRepository;
import com.campus.trade.repository.ReviewRepository;
import com.campus.trade.repository.TradeOrderRepository;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SellerRatingServiceTest {

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private TradeOrderRepository tradeOrderRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ReportRepository reportRepository;

    @InjectMocks
    private SellerRatingService sellerRatingService;

    @Test
    void summariesForSellersBuildsHighTrustPortrait() {
        Long sellerId = 7L;
        when(reviewRepository.summarizeSellerRatings(anyCollection())).thenReturn(List.of(reviewStats(
            sellerId,
            4.7,
            4.8,
            4.6,
            4.7,
            10L,
            9L,
            0L
        )));
        when(tradeOrderRepository.summarizeSellerOrders(anyCollection(), eq(StatusValues.ORDER_FINISHED), eq(StatusValues.ORDER_CANCELLED)))
            .thenReturn(List.of(orderStats(sellerId, 12L, 11L, 1L)));
        when(productRepository.summarizeSellerProducts(
            anyCollection(),
            eq(StatusValues.PRODUCT_LISTING_SALE),
            eq(StatusValues.PRODUCT_LISTING_WANTED),
            eq(StatusValues.PRODUCT_ON_SALE),
            eq(StatusValues.PRODUCT_SOLD)
        )).thenReturn(List.of(productStats(sellerId, 9L, 8L, 1L, 4L, 3L, 20L, 15L)));
        when(reportRepository.summarizeApprovedSellerReports(anyCollection(), eq(StatusValues.REPORT_RESOLVED)))
            .thenReturn(List.of(reportStats(sellerId, 0L)));

        Map<Long, SellerRatingService.SellerRatingSummary> summaries = sellerRatingService.summariesForSellers(List.of(sellerId));
        SellerRatingService.SellerRatingSummary summary = summaries.get(sellerId);

        assertThat(summary).isNotNull();
        assertThat(summary.profileLevel()).isEqualTo("高信誉卖家");
        assertThat(summary.trustScore()).isGreaterThanOrEqualTo(82);
        assertThat(summary.positiveReviewRate()).isEqualTo(0.9);
        assertThat(summary.completionRate()).isEqualTo(0.9167);
        assertThat(summary.inventorySellThroughRate()).isEqualTo(0.75);
        assertThat(summary.strengths()).isNotEmpty();
        assertThat(summary.watchouts()).isEmpty();
    }

    @Test
    void summariesForSellersMarksRiskSellerWhenSignalsArePoor() {
        Long sellerId = 19L;
        when(reviewRepository.summarizeSellerRatings(anyCollection())).thenReturn(List.of(reviewStats(
            sellerId,
            3.6,
            3.4,
            3.7,
            3.5,
            6L,
            2L,
            2L
        )));
        when(tradeOrderRepository.summarizeSellerOrders(anyCollection(), eq(StatusValues.ORDER_FINISHED), eq(StatusValues.ORDER_CANCELLED)))
            .thenReturn(List.of(orderStats(sellerId, 8L, 2L, 4L)));
        when(productRepository.summarizeSellerProducts(
            anyCollection(),
            eq(StatusValues.PRODUCT_LISTING_SALE),
            eq(StatusValues.PRODUCT_LISTING_WANTED),
            eq(StatusValues.PRODUCT_ON_SALE),
            eq(StatusValues.PRODUCT_SOLD)
        )).thenReturn(List.of(productStats(sellerId, 6L, 6L, 0L, 5L, 0L, 18L, 2L)));
        when(reportRepository.summarizeApprovedSellerReports(anyCollection(), eq(StatusValues.REPORT_RESOLVED)))
            .thenReturn(List.of(reportStats(sellerId, 2L)));

        Map<Long, SellerRatingService.SellerRatingSummary> summaries = sellerRatingService.summariesForSellers(List.of(sellerId));
        SellerRatingService.SellerRatingSummary summary = summaries.get(sellerId);

        assertThat(summary).isNotNull();
        assertThat(summary.profileLevel()).isEqualTo("需重点关注");
        assertThat(summary.cancellationRate()).isEqualTo(0.5);
        assertThat(summary.reportRate()).isEqualTo(0.3333);
        assertThat(summary.watchouts()).isNotEmpty();
        assertThat(summary.summaryText()).contains("风险");
    }

    private ReviewRepository.SellerRatingStats reviewStats(Long sellerId,
                                                           Double averageRating,
                                                           Double averageDescriptionMatchScore,
                                                           Double averageCommunicationScore,
                                                           Double averagePunctualityScore,
                                                           Long reviewCount,
                                                           Long positiveReviewCount,
                                                           Long lowRatingReviewCount) {
        return new ReviewRepository.SellerRatingStats() {
            @Override
            public Long getSellerId() {
                return sellerId;
            }

            @Override
            public Double getAverageRating() {
                return averageRating;
            }

            @Override
            public Double getAverageDescriptionMatchScore() {
                return averageDescriptionMatchScore;
            }

            @Override
            public Double getAverageCommunicationScore() {
                return averageCommunicationScore;
            }

            @Override
            public Double getAveragePunctualityScore() {
                return averagePunctualityScore;
            }

            @Override
            public Long getReviewCount() {
                return reviewCount;
            }

            @Override
            public Long getPositiveReviewCount() {
                return positiveReviewCount;
            }

            @Override
            public Long getLowRatingReviewCount() {
                return lowRatingReviewCount;
            }
        };
    }

    private TradeOrderRepository.SellerOrderStats orderStats(Long sellerId,
                                                             Long sellerOrderCount,
                                                             Long completedTradeCount,
                                                             Long cancelledOrderCount) {
        return new TradeOrderRepository.SellerOrderStats() {
            @Override
            public Long getSellerId() {
                return sellerId;
            }

            @Override
            public Long getSellerOrderCount() {
                return sellerOrderCount;
            }

            @Override
            public Long getCompletedTradeCount() {
                return completedTradeCount;
            }

            @Override
            public Long getCancelledOrderCount() {
                return cancelledOrderCount;
            }
        };
    }

    private ProductRepository.SellerProductStats productStats(Long sellerId,
                                                              Long publishedProductCount,
                                                              Long saleListingCount,
                                                              Long wantedListingCount,
                                                              Long onSaleProductCount,
                                                              Long soldOutProductCount,
                                                              Long totalSaleQuantity,
                                                              Long totalSoldQuantity) {
        return new ProductRepository.SellerProductStats() {
            @Override
            public Long getSellerId() {
                return sellerId;
            }

            @Override
            public Long getPublishedProductCount() {
                return publishedProductCount;
            }

            @Override
            public Long getSaleListingCount() {
                return saleListingCount;
            }

            @Override
            public Long getWantedListingCount() {
                return wantedListingCount;
            }

            @Override
            public Long getOnSaleProductCount() {
                return onSaleProductCount;
            }

            @Override
            public Long getSoldOutProductCount() {
                return soldOutProductCount;
            }

            @Override
            public Long getTotalSaleQuantity() {
                return totalSaleQuantity;
            }

            @Override
            public Long getTotalSoldQuantity() {
                return totalSoldQuantity;
            }
        };
    }

    private ReportRepository.SellerReportStats reportStats(Long sellerId, Long approvedReportedProductCount) {
        return new ReportRepository.SellerReportStats() {
            @Override
            public Long getSellerId() {
                return sellerId;
            }

            @Override
            public Long getApprovedReportedProductCount() {
                return approvedReportedProductCount;
            }
        };
    }
}
