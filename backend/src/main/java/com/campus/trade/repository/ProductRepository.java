package com.campus.trade.repository;

import com.campus.trade.model.Product;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {

    @EntityGraph(attributePaths = {"seller", "category"})
    @Query("""
        SELECT p
        FROM Product p
        WHERE (:status IS NULL OR p.status = :status)
          AND (:categoryId IS NULL OR p.category.categoryId = :categoryId)
          AND (:sellerId IS NULL OR p.seller.userId = :sellerId)
          AND (
            :keyword IS NULL
            OR LOWER(p.productName) LIKE LOWER(CONCAT('%', :keyword, '%'))
            OR LOWER(p.description) LIKE LOWER(CONCAT('%', :keyword, '%'))
          )
        ORDER BY p.createTime DESC
        """)
    List<Product> search(@Param("status") String status,
                         @Param("categoryId") Long categoryId,
                         @Param("sellerId") Long sellerId,
                         @Param("keyword") String keyword);

    @EntityGraph(attributePaths = {"seller", "category"})
    Optional<Product> findByProductId(Long productId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"seller", "category"})
    @Query("SELECT p FROM Product p WHERE p.productId = :productId")
    Optional<Product> findLockedByProductId(@Param("productId") Long productId);

    long countByStatus(String status);

    long countBySellerUserId(Long sellerId);
}
