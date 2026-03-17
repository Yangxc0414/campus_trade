package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.dto.ReviewDtos;
import com.campus.trade.model.Product;
import com.campus.trade.model.Review;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.ReviewRepository;
import com.campus.trade.repository.TradeOrderRepository;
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
            .map(review -> new ReviewDtos.ReviewView(
                review.getReviewId(),
                review.getUser().getUserId(),
                review.getUser().getUsername(),
                review.getRating(),
                review.getComment(),
                review.getReviewTime()
            ))
            .toList();
    }

    @Transactional
    public ReviewDtos.ReviewView createReview(Long productId, UserInfo currentUser, ReviewDtos.ReviewCreateRequest request) {
        Product product = productService.requireProduct(productId);
        if (product.getSeller().getUserId().equals(currentUser.getUserId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "不能评价自己发布的商品");
        }
        if (!tradeOrderRepository.hasCompletedPurchase(currentUser.getUserId(), productId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "只有完成交易后的商品才能评价");
        }
        if (reviewRepository.countByUserUserIdAndProductProductId(currentUser.getUserId(), productId) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "该商品已评价");
        }

        Review review = Review.builder()
            .user(currentUser)
            .product(product)
            .rating(request.getRating())
            .comment(request.getComment().trim())
            .build();
        Review saved = reviewRepository.save(review);
        return new ReviewDtos.ReviewView(
            saved.getReviewId(),
            currentUser.getUserId(),
            currentUser.getUsername(),
            saved.getRating(),
            saved.getComment(),
            saved.getReviewTime()
        );
    }
}
