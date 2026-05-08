package com.campus.trade.repository;

import com.campus.trade.model.Product;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {

    interface SellerProductStats {
        Long getSellerId();

        Long getPublishedProductCount();

        Long getSaleListingCount();

        Long getWantedListingCount();

        Long getOnSaleProductCount();

        Long getSoldOutProductCount();

        Long getTotalSaleQuantity();

        Long getTotalSoldQuantity();
    }

    long countByCategoryCategoryId(Long categoryId);

    @EntityGraph(attributePaths = {"seller", "category"})
    @Query("""
        SELECT p
        FROM Product p
        WHERE (:status IS NULL OR p.status = :status)
          AND (:listingType IS NULL OR p.listingType = :listingType)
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
                         @Param("listingType") String listingType,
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

    @Query("""
        SELECT
            p.seller.userId AS sellerId,
            COUNT(p.productId) AS publishedProductCount,
            SUM(CASE WHEN p.listingType = :saleListingType THEN 1 ELSE 0 END) AS saleListingCount,
            SUM(CASE WHEN p.listingType = :wantedListingType THEN 1 ELSE 0 END) AS wantedListingCount,
            SUM(CASE WHEN p.status = :onSaleStatus THEN 1 ELSE 0 END) AS onSaleProductCount,
            SUM(CASE WHEN p.status = :soldStatus THEN 1 ELSE 0 END) AS soldOutProductCount,
            SUM(CASE WHEN p.listingType = :saleListingType THEN COALESCE(p.totalQuantity, 1) ELSE 0 END) AS totalSaleQuantity,
            SUM(CASE WHEN p.listingType = :saleListingType THEN COALESCE(p.soldQuantity, 0) ELSE 0 END) AS totalSoldQuantity
        FROM Product p
        WHERE p.seller.userId IN :sellerIds
        GROUP BY p.seller.userId
        """)
    List<SellerProductStats> summarizeSellerProducts(@Param("sellerIds") Collection<Long> sellerIds,
                                                     @Param("saleListingType") String saleListingType,
                                                     @Param("wantedListingType") String wantedListingType,
                                                     @Param("onSaleStatus") String onSaleStatus,
                                                     @Param("soldStatus") String soldStatus);
}
