package com.campus.trade.repository;

import com.campus.trade.model.ProductAuditLog;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductAuditLogRepository extends JpaRepository<ProductAuditLog, Long> {

    @EntityGraph(attributePaths = {"operator"})
    List<ProductAuditLog> findByProductProductIdOrderByCreateTimeAscLogIdAsc(Long productId);

    @Modifying
    @Query("DELETE FROM ProductAuditLog log WHERE log.product.productId = :productId")
    void deleteByProductId(@Param("productId") Long productId);
}
