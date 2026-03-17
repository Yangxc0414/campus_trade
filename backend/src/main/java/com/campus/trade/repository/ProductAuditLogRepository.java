package com.campus.trade.repository;

import com.campus.trade.model.ProductAuditLog;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductAuditLogRepository extends JpaRepository<ProductAuditLog, Long> {

    @EntityGraph(attributePaths = {"operator"})
    List<ProductAuditLog> findByProductProductIdOrderByCreateTimeAsc(Long productId);
}
