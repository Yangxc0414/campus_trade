package com.campus.trade.service;

import com.campus.trade.common.StatusValues;
import com.campus.trade.repository.ProductRepository;
import com.campus.trade.repository.ReportRepository;
import com.campus.trade.repository.ReviewRepository;
import com.campus.trade.repository.TradeOrderRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SellerRatingService {

    private final ReviewRepository reviewRepository;
    private final TradeOrderRepository tradeOrderRepository;
    private final ProductRepository productRepository;
    private final ReportRepository reportRepository;

    public SellerRatingSummary summaryForSeller(Long sellerId) {
        if (sellerId == null) {
            return SellerRatingSummary.empty();
        }
        return summariesForSellers(List.of(sellerId)).getOrDefault(sellerId, SellerRatingSummary.empty());
    }

    public Map<Long, SellerRatingSummary> summariesForSellers(Collection<Long> sellerIds) {
        if (sellerIds == null || sellerIds.isEmpty()) {
            return Map.of();
        }

        Map<Long, MutableSellerSummary> mutableSummaries = new LinkedHashMap<>();
        sellerIds.stream()
            .filter(Objects::nonNull)
            .distinct()
            .forEach(sellerId -> mutableSummaries.put(sellerId, new MutableSellerSummary()));

        if (mutableSummaries.isEmpty()) {
            return Map.of();
        }

        reviewRepository.summarizeSellerRatings(mutableSummaries.keySet()).forEach(row -> {
            MutableSellerSummary summary = mutableSummaries.get(row.getSellerId());
            if (summary == null) {
                return;
            }
            summary.rating = roundScore(row.getAverageRating());
            summary.ratingCount = count(row.getReviewCount());
            summary.descriptionMatchRating = roundScore(row.getAverageDescriptionMatchScore());
            summary.communicationRating = roundScore(row.getAverageCommunicationScore());
            summary.punctualityRating = roundScore(row.getAveragePunctualityScore());
            summary.positiveReviewCount = count(row.getPositiveReviewCount());
            summary.lowRatingReviewCount = count(row.getLowRatingReviewCount());
        });

        tradeOrderRepository.summarizeSellerOrders(
            mutableSummaries.keySet(),
            StatusValues.ORDER_FINISHED,
            StatusValues.ORDER_CANCELLED
        ).forEach(row -> {
            MutableSellerSummary summary = mutableSummaries.get(row.getSellerId());
            if (summary == null) {
                return;
            }
            summary.sellerOrderCount = count(row.getSellerOrderCount());
            summary.completedTradeCount = count(row.getCompletedTradeCount());
            summary.cancelledOrderCount = count(row.getCancelledOrderCount());
        });

        productRepository.summarizeSellerProducts(
            mutableSummaries.keySet(),
            StatusValues.PRODUCT_LISTING_SALE,
            StatusValues.PRODUCT_LISTING_WANTED,
            StatusValues.PRODUCT_ON_SALE,
            StatusValues.PRODUCT_SOLD
        ).forEach(row -> {
            MutableSellerSummary summary = mutableSummaries.get(row.getSellerId());
            if (summary == null) {
                return;
            }
            summary.publishedProductCount = count(row.getPublishedProductCount());
            summary.saleListingCount = count(row.getSaleListingCount());
            summary.wantedListingCount = count(row.getWantedListingCount());
            summary.onSaleProductCount = count(row.getOnSaleProductCount());
            summary.soldOutProductCount = count(row.getSoldOutProductCount());
            summary.totalSaleQuantity = count(row.getTotalSaleQuantity());
            summary.totalSoldQuantity = count(row.getTotalSoldQuantity());
        });

        reportRepository.summarizeApprovedSellerReports(
            mutableSummaries.keySet(),
            StatusValues.REPORT_RESOLVED
        ).forEach(row -> {
            MutableSellerSummary summary = mutableSummaries.get(row.getSellerId());
            if (summary == null) {
                return;
            }
            summary.approvedReportedProductCount = count(row.getApprovedReportedProductCount());
        });

        Map<Long, SellerRatingSummary> summaries = new LinkedHashMap<>();
        mutableSummaries.forEach((sellerId, summary) -> summaries.put(sellerId, toSummary(summary)));
        return summaries;
    }

    private long count(Long value) {
        return value == null ? 0L : value;
    }

    private Double roundScore(Double rating) {
        if (rating == null) {
            return null;
        }
        return BigDecimal.valueOf(rating).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private Double ratio(long numerator, long denominator) {
        if (denominator <= 0) {
            return 0.0;
        }
        return BigDecimal.valueOf(numerator)
            .divide(BigDecimal.valueOf(denominator), 4, RoundingMode.HALF_UP)
            .doubleValue();
    }

    private SellerRatingSummary toSummary(MutableSellerSummary raw) {
        double positiveReviewRate = safeRatio(raw.positiveReviewCount, raw.ratingCount);
        double lowRatingReviewRate = safeRatio(raw.lowRatingReviewCount, raw.ratingCount);
        double completionRate = safeRatio(raw.completedTradeCount, raw.sellerOrderCount);
        double cancellationRate = safeRatio(raw.cancelledOrderCount, raw.sellerOrderCount);
        double reportRate = safeRatio(raw.approvedReportedProductCount, raw.publishedProductCount);
        double inventorySellThroughRate = safeRatio(raw.totalSoldQuantity, raw.totalSaleQuantity);
        double disputeFreeRate = clamp01(1.0d - reportRate);
        double evidenceScore = calculateEvidenceScore(raw.ratingCount, raw.completedTradeCount, raw.sellerOrderCount, raw.publishedProductCount);
        String evidenceLevel = evidenceLevel(evidenceScore);
        int trustScore = calculateTrustScore(raw, positiveReviewRate, completionRate, cancellationRate, reportRate, inventorySellThroughRate, evidenceScore);
        String profileLevel = determineProfileLevel(raw, trustScore, completionRate, cancellationRate, reportRate, lowRatingReviewRate, evidenceLevel);
        String summaryText = buildProfileSummary(profileLevel, evidenceLevel);
        List<String> strengths = buildStrengths(raw, positiveReviewRate, completionRate, reportRate, inventorySellThroughRate);
        List<String> watchouts = buildWatchouts(raw, lowRatingReviewRate, cancellationRate, reportRate, inventorySellThroughRate, evidenceLevel);

        return new SellerRatingSummary(
            raw.rating,
            raw.ratingCount,
            raw.descriptionMatchRating,
            raw.communicationRating,
            raw.punctualityRating,
            raw.positiveReviewCount,
            positiveReviewRate,
            raw.lowRatingReviewCount,
            lowRatingReviewRate,
            raw.sellerOrderCount,
            raw.completedTradeCount,
            raw.cancelledOrderCount,
            completionRate,
            cancellationRate,
            raw.publishedProductCount,
            raw.saleListingCount,
            raw.wantedListingCount,
            raw.onSaleProductCount,
            raw.soldOutProductCount,
            raw.totalSaleQuantity,
            raw.totalSoldQuantity,
            inventorySellThroughRate,
            raw.approvedReportedProductCount,
            reportRate,
            disputeFreeRate,
            trustScore,
            profileLevel,
            evidenceLevel,
            summaryText,
            List.copyOf(strengths),
            List.copyOf(watchouts)
        );
    }

    private double calculateEvidenceScore(long ratingCount,
                                          long completedTradeCount,
                                          long sellerOrderCount,
                                          long publishedProductCount) {
        double reviewSignal = clamp01(ratingCount / 6.0d);
        double tradeSignal = clamp01(completedTradeCount / 8.0d);
        double orderSignal = clamp01(sellerOrderCount / 10.0d);
        double listingSignal = clamp01(publishedProductCount / 10.0d);
        return roundRatio(reviewSignal * 0.4d + tradeSignal * 0.35d + orderSignal * 0.15d + listingSignal * 0.1d);
    }

    private String evidenceLevel(double evidenceScore) {
        if (evidenceScore >= 0.75d) {
            return "high";
        }
        if (evidenceScore >= 0.35d) {
            return "medium";
        }
        return "low";
    }

    private int calculateTrustScore(MutableSellerSummary raw,
                                    double positiveReviewRate,
                                    double completionRate,
                                    double cancellationRate,
                                    double reportRate,
                                    double inventorySellThroughRate,
                                    double evidenceScore) {
        double ratingSignal = normalizedRatingSignal(raw);
        double completionSignal = raw.sellerOrderCount > 0 ? completionRate : 0.42d;
        double cancellationControl = raw.sellerOrderCount > 0 ? clamp01(1.0d - cancellationRate) : 0.45d;
        double reportControl = raw.publishedProductCount > 0 ? clamp01(1.0d - reportRate) : 0.5d;
        double positiveReviewSignal = raw.ratingCount > 0 ? positiveReviewRate : 0.45d;
        double sellThroughSignal = raw.totalSaleQuantity > 0 ? inventorySellThroughRate : 0.45d;

        double rawScore = 100.0d * (
            ratingSignal * 0.36d
                + completionSignal * 0.20d
                + cancellationControl * 0.12d
                + reportControl * 0.12d
                + positiveReviewSignal * 0.10d
                + sellThroughSignal * 0.10d
        );
        double evidenceWeight = 0.60d + evidenceScore * 0.40d;
        return (int) Math.round(clamp(rawScore * evidenceWeight, 0.0d, 100.0d));
    }

    private double normalizedRatingSignal(MutableSellerSummary raw) {
        double fallback = raw.rating != null ? clamp01(raw.rating / 5.0d) : 0.45d;
        double description = raw.descriptionMatchRating != null ? clamp01(raw.descriptionMatchRating / 5.0d) : fallback;
        double communication = raw.communicationRating != null ? clamp01(raw.communicationRating / 5.0d) : fallback;
        double punctuality = raw.punctualityRating != null ? clamp01(raw.punctualityRating / 5.0d) : fallback;
        return roundRatio((description + communication + punctuality) / 3.0d);
    }

    private String determineProfileLevel(MutableSellerSummary raw,
                                         int trustScore,
                                         double completionRate,
                                         double cancellationRate,
                                         double reportRate,
                                         double lowRatingReviewRate,
                                         String evidenceLevel) {
        boolean insufficientEvidence = "low".equals(evidenceLevel)
            && raw.ratingCount == 0
            && raw.sellerOrderCount < 3
            && raw.publishedProductCount < 3;
        if (insufficientEvidence) {
            return "画像形成中";
        }
        if (reportRate >= 0.15d
            || cancellationRate >= 0.35d
            || lowRatingReviewRate >= 0.35d
            || (raw.rating != null && raw.ratingCount >= 3 && raw.rating < 3.5d)) {
            return "需重点关注";
        }
        if (trustScore >= 82
            && completionRate >= 0.80d
            && reportRate <= 0.05d
            && (raw.rating == null || raw.rating >= 4.4d)) {
            return "高信誉卖家";
        }
        if (trustScore >= 68 && completionRate >= 0.65d && reportRate <= 0.10d) {
            return "稳定卖家";
        }
        return "普通卖家";
    }

    private String buildProfileSummary(String profileLevel, String evidenceLevel) {
        if ("画像形成中".equals(profileLevel)) {
            return "当前成交和评价样本还比较少，画像仍在形成期，更适合结合商品详情和聊天沟通一起判断。";
        }
        if ("高信誉卖家".equals(profileLevel)) {
            return "当前成交完成率、评价维度和纠纷控制都比较稳定，属于平台内更值得优先信任的一类卖家。";
        }
        if ("稳定卖家".equals(profileLevel)) {
            return "整体交易表现较稳，没有明显高风险信号，适合结合具体商品信息继续判断。";
        }
        if ("需重点关注".equals(profileLevel)) {
            return "当前存在取消、低分评价或成立举报偏高等风险信号，交易前建议重点核对描述、履约方式和历史评价。";
        }
        if ("low".equals(evidenceLevel)) {
            return "当前画像可参考，但样本量还不够大，建议结合最近评价和订单情况一起看。";
        }
        return "当前信誉表现整体中性，既有可参考的正向信号，也需要结合评价细节和订单波动继续观察。";
    }

    private List<String> buildStrengths(MutableSellerSummary raw,
                                        double positiveReviewRate,
                                        double completionRate,
                                        double reportRate,
                                        double inventorySellThroughRate) {
        List<String> strengths = new ArrayList<>();
        if (raw.rating != null && raw.ratingCount >= 3 && raw.rating >= 4.5d) {
            strengths.add("综合评分 " + formatScore(raw.rating) + "，累计 " + raw.ratingCount + " 条评价。");
        }
        if (raw.ratingCount >= 3 && positiveReviewRate >= 0.75d) {
            strengths.add("正向评价占比 " + formatPercentValue(positiveReviewRate) + "，交易反馈整体偏正面。");
        }
        if (raw.sellerOrderCount >= 4 && completionRate >= 0.75d) {
            strengths.add("卖家相关订单完成率 " + formatPercentValue(completionRate) + "，履约稳定性较好。");
        }
        if (raw.publishedProductCount >= 4 && reportRate <= 0.05d) {
            strengths.add("成立举报率仅 " + formatPercentValue(reportRate) + "，当前纠纷风险较低。");
        }
        if (raw.saleListingCount >= 3 && raw.totalSaleQuantity > 0 && inventorySellThroughRate >= 0.55d) {
            strengths.add("出售商品历史消化率 " + formatPercentValue(inventorySellThroughRate) + "，成交转化表现较稳。");
        }
        if (strengths.isEmpty() && raw.ratingCount == 0 && raw.approvedReportedProductCount == 0 && raw.cancelledOrderCount == 0) {
            strengths.add("当前没有明显负面历史记录，可先结合商品详情和沟通情况继续判断。");
        }
        return limitItems(strengths);
    }

    private List<String> buildWatchouts(MutableSellerSummary raw,
                                        double lowRatingReviewRate,
                                        double cancellationRate,
                                        double reportRate,
                                        double inventorySellThroughRate,
                                        String evidenceLevel) {
        List<String> watchouts = new ArrayList<>();
        if ("low".equals(evidenceLevel)) {
            watchouts.add("当前成交与评价样本偏少，画像参考性有限。");
        }
        if (raw.ratingCount >= 4 && lowRatingReviewRate >= 0.25d) {
            watchouts.add("低分评价占比 " + formatPercentValue(lowRatingReviewRate) + "，建议先查看评价细节。");
        }
        if (raw.sellerOrderCount >= 4 && cancellationRate >= 0.25d) {
            watchouts.add("订单取消率达到 " + formatPercentValue(cancellationRate) + "，履约稳定性需要继续观察。");
        }
        if (raw.publishedProductCount >= 4 && reportRate >= 0.12d) {
            watchouts.add("成立举报率为 " + formatPercentValue(reportRate) + "，交易前建议重点核对描述与真实成色。");
        }
        if (raw.saleListingCount >= 4 && raw.totalSaleQuantity > 0 && inventorySellThroughRate <= 0.25d) {
            watchouts.add("出售商品消化率仅 " + formatPercentValue(inventorySellThroughRate) + "，可能存在定价或描述吸引力不足。");
        }
        return limitItems(watchouts);
    }

    private List<String> limitItems(List<String> items) {
        return items.stream()
            .filter(Objects::nonNull)
            .map(String::trim)
            .filter(value -> !value.isBlank())
            .distinct()
            .limit(4)
            .toList();
    }

    private double safeRatio(long numerator, long denominator) {
        Double value = ratio(numerator, denominator);
        return value == null ? 0.0d : value;
    }

    private double roundRatio(double value) {
        return BigDecimal.valueOf(value).setScale(4, RoundingMode.HALF_UP).doubleValue();
    }

    private double clamp01(double value) {
        return clamp(value, 0.0d, 1.0d);
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private String formatPercentValue(double value) {
        return BigDecimal.valueOf(clamp01(value) * 100.0d).setScale(1, RoundingMode.HALF_UP).toPlainString() + "%";
    }

    private String formatScore(double value) {
        return BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP).toPlainString();
    }

    public record SellerRatingSummary(
        Double rating,
        long ratingCount,
        Double descriptionMatchRating,
        Double communicationRating,
        Double punctualityRating,
        long positiveReviewCount,
        Double positiveReviewRate,
        long lowRatingReviewCount,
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
        long totalSaleQuantity,
        long totalSoldQuantity,
        Double inventorySellThroughRate,
        long approvedReportedProductCount,
        Double reportRate,
        Double disputeFreeRate,
        int trustScore,
        String profileLevel,
        String evidenceLevel,
        String summaryText,
        List<String> strengths,
        List<String> watchouts
    ) {

        public static SellerRatingSummary empty() {
            return new SellerRatingSummary(
                null,
                0L,
                null,
                null,
                null,
                0L,
                0.0,
                0L,
                0.0,
                0L,
                0L,
                0L,
                0.0,
                0.0,
                0L,
                0L,
                0L,
                0L,
                0L,
                0L,
                0L,
                0.0,
                0L,
                0.0,
                1.0,
                0,
                "画像形成中",
                "low",
                "当前还没有足够的成交和评价样本，信誉画像会随着真实交易逐步形成。",
                List.of(),
                List.of("当前样本较少，建议结合商品详情和沟通情况一起判断。")
            );
        }
    }

    private static final class MutableSellerSummary {
        private Double rating;
        private long ratingCount;
        private Double descriptionMatchRating;
        private Double communicationRating;
        private Double punctualityRating;
        private long positiveReviewCount;
        private long lowRatingReviewCount;
        private long sellerOrderCount;
        private long completedTradeCount;
        private long cancelledOrderCount;
        private long publishedProductCount;
        private long saleListingCount;
        private long wantedListingCount;
        private long onSaleProductCount;
        private long soldOutProductCount;
        private long totalSaleQuantity;
        private long totalSoldQuantity;
        private long approvedReportedProductCount;
    }
}
