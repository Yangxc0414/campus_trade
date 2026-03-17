package com.campus.trade.repository;

import com.campus.trade.model.Review;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    List<Review> findAllByProductProductIdOrderByReviewTimeDesc(Long productId);

    long countByUserUserIdAndProductProductId(Long userId, Long productId);

    @Query("""
        SELECT COALESCE(AVG(r.rating), 0)
        FROM Review r
        WHERE r.product.seller.userId = :sellerId
        """)
    Double averageSellerRating(@Param("sellerId") Long sellerId);
}
