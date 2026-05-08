package com.campus.trade.repository;

import com.campus.trade.model.OrderStatusLog;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderStatusLogRepository extends JpaRepository<OrderStatusLog, Long> {

    @EntityGraph(attributePaths = {"operator"})
    List<OrderStatusLog> findByOrderOrderIdInOrderByCreateTimeAscLogIdAsc(List<Long> orderIds);

    @Modifying
    @Query("""
        DELETE FROM OrderStatusLog log
        WHERE log.order.orderId IN :orderIds
        """)
    void deleteByOrderIds(@Param("orderIds") Collection<Long> orderIds);
}
