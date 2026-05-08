package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.dto.ReviewDtos;
import com.campus.trade.model.Product;
import com.campus.trade.model.Review;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.ReviewRepository;
import com.campus.trade.repository.TradeOrderRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final ProductService productService;
    private final TradeOrderRepository tradeOrderRepository;

    public List<ReviewDtos.ReviewView> listByProduct(Long productId) {
        return reviewRepository.findAllByProductProductIdOrderByReviewTimeDesc(productId)
            .stream()
            .map(this::toView)
            .toList();
    }

    @Transactional
    public ReviewDtos.ReviewView createReview(Long productId, UserInfo currentUser, ReviewDtos.ReviewCreateRequest request) {
        if (currentUser == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "请先登录后再评价商品");
        }

        Product product = productService.requireProduct(productId);
        if (!productService.isSaleListing(product)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "当前仅出售类商品支持评价");
        }
        if (product.getSeller().getUserId().equals(currentUser.getUserId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "不能评价自己发布的商品");
        }
        if (!tradeOrderRepository.hasCompletedPurchase(currentUser.getUserId(), productId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "只有完成交易后的商品才能评价");
        }
        if (reviewRepository.countByUserUserIdAndProductProductId(currentUser.getUserId(), productId) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "该商品已评价");
        }

        ReviewScores scores = normalizeScores(request);
        Review review = Review.builder()
            .user(currentUser)
            .product(product)
            .rating(scores.rating())
            .descriptionMatchScore(scores.descriptionMatchScore())
            .communicationScore(scores.communicationScore())
            .punctualityScore(scores.punctualityScore())
            .comment(request.getComment().trim())
            .build();
        return toView(reviewRepository.save(review));
    }

    private ReviewDtos.ReviewView toView(Review review) {
        return new ReviewDtos.ReviewView(
            review.getReviewId(),
            review.getUser().getUserId(),
            review.getUser().getUsername(),
            review.getRating(),
            scoreOrRating(review.getDescriptionMatchScore(), review.getRating()),
            scoreOrRating(review.getCommunicationScore(), review.getRating()),
            scoreOrRating(review.getPunctualityScore(), review.getRating()),
            review.getComment(),
            review.getReviewTime()
        );
    }

    private ReviewScores normalizeScores(ReviewDtos.ReviewCreateRequest request) {
        Integer descriptionMatchScore = request.getDescriptionMatchScore();
        Integer communicationScore = request.getCommunicationScore();
        Integer punctualityScore = request.getPunctualityScore();
        Integer legacyRating = request.getRating();

        boolean hasDimensions = descriptionMatchScore != null || communicationScore != null || punctualityScore != null;
        if (!hasDimensions) {
            if (legacyRating == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "请填写完整的评价维度");
            }
            descriptionMatchScore = legacyRating;
            communicationScore = legacyRating;
            punctualityScore = legacyRating;
        } else if (descriptionMatchScore == null || communicationScore == null || punctualityScore == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "请完整填写描述一致、沟通效率和履约准时评分");
        }

        return new ReviewScores(
            roundedAverage(descriptionMatchScore, communicationScore, punctualityScore),
            descriptionMatchScore,
            communicationScore,
            punctualityScore
        );
    }

    private Integer scoreOrRating(Integer score, Integer fallbackRating) {
        return score != null ? score : fallbackRating;
    }

    private Integer roundedAverage(int descriptionMatchScore, int communicationScore, int punctualityScore) {
        double average = (descriptionMatchScore + communicationScore + punctualityScore) / 3.0;
        return BigDecimal.valueOf(average).setScale(0, RoundingMode.HALF_UP).intValue();
    }

    private record ReviewScores(
        Integer rating,
        Integer descriptionMatchScore,
        Integer communicationScore,
        Integer punctualityScore
    ) {
    }
}
