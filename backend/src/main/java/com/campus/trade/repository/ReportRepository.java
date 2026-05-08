package com.campus.trade.repository;

import com.campus.trade.model.Report;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReportRepository extends JpaRepository<Report, Long> {

    interface SellerReportStats {
        Long getSellerId();

        Long getApprovedReportedProductCount();
    }

    @Query("""
        SELECT COUNT(r)
        FROM Report r
        WHERE r.reporter.userId = :reporterId
          AND r.product.productId = :productId
          AND r.status = :status
        """)
    long countByReporterAndProductAndStatus(@Param("reporterId") Long reporterId,
                                            @Param("productId") Long productId,
                                            @Param("status") String status);

    @Query("""
        SELECT COUNT(r)
        FROM Report r
        WHERE r.reporter.userId = :reporterId
          AND r.product.productId = :productId
        """)
    long countByReporterAndProduct(@Param("reporterId") Long reporterId,
                                   @Param("productId") Long productId);

    long countByProductProductId(Long productId);

    @Modifying
    @Query("DELETE FROM Report r WHERE r.product.productId = :productId")
    void deleteByProductId(@Param("productId") Long productId);

    @Query("""
        SELECT r
        FROM Report r
        JOIN FETCH r.reporter
        JOIN FETCH r.product p
        JOIN FETCH p.seller
        ORDER BY r.reportTime DESC
        """)
    List<Report> findAllDetailed();

    @EntityGraph(attributePaths = {"reporter", "product", "product.seller", "product.category"})
    Optional<Report> findByReportId(Long reportId);

    @EntityGraph(attributePaths = {"reporter", "product", "product.seller", "product.category"})
    List<Report> findTop5ByReporterUserIdOrderByReportTimeDesc(Long reporterId);

    @EntityGraph(attributePaths = {"reporter", "product", "product.seller", "product.category"})
    List<Report> findTop5ByProductSellerUserIdOrderByReportTimeDesc(Long sellerId);

    long countByStatus(String status);

    @Query("""
        SELECT
            r.product.seller.userId AS sellerId,
            COUNT(DISTINCT r.product.productId) AS approvedReportedProductCount
        FROM Report r
        WHERE r.product.seller.userId IN :sellerIds
          AND r.status = :resolvedStatus
        GROUP BY r.product.seller.userId
        """)
    List<SellerReportStats> summarizeApprovedSellerReports(@Param("sellerIds") Collection<Long> sellerIds,
                                                           @Param("resolvedStatus") String resolvedStatus);
}
