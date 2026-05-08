package com.campus.trade.repository;

import com.campus.trade.model.Review;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    interface SellerRatingStats {
        Long getSellerId();

        Double getAverageRating();

        Double getAverageDescriptionMatchScore();

        Double getAverageCommunicationScore();

        Double getAveragePunctualityScore();

        Long getReviewCount();

        Long getPositiveReviewCount();

        Long getLowRatingReviewCount();
    }

    List<Review> findAllByProductProductIdOrderByReviewTimeDesc(Long productId);

    long countByProductProductId(Long productId);

    @Modifying
    @Query("DELETE FROM Review r WHERE r.product.productId = :productId")
    void deleteByProductId(@Param("productId") Long productId);

    long countByUserUserIdAndProductProductId(Long userId, Long productId);

    @Query("""
        SELECT
            r.product.seller.userId AS sellerId,
            AVG((COALESCE(r.descriptionMatchScore, r.rating) + COALESCE(r.communicationScore, r.rating)
                + COALESCE(r.punctualityScore, r.rating)) / 3.0) AS averageRating,
            AVG(COALESCE(r.descriptionMatchScore, r.rating)) AS averageDescriptionMatchScore,
            AVG(COALESCE(r.communicationScore, r.rating)) AS averageCommunicationScore,
            AVG(COALESCE(r.punctualityScore, r.rating)) AS averagePunctualityScore,
            COUNT(r.reviewId) AS reviewCount,
            COUNT(CASE WHEN COALESCE(r.rating, 0) >= 4 THEN r.reviewId ELSE null END) AS positiveReviewCount,
            COUNT(CASE WHEN COALESCE(r.rating, 0) <= 2 THEN r.reviewId ELSE null END) AS lowRatingReviewCount
        FROM Review r
        WHERE r.product.seller.userId IN :sellerIds
        GROUP BY r.product.seller.userId
        """)
    List<SellerRatingStats> summarizeSellerRatings(@Param("sellerIds") Collection<Long> sellerIds);
}
