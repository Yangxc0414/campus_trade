package com.campus.trade.repository;

import com.campus.trade.model.OrderStatusLog;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderStatusLogRepository extends JpaRepository<OrderStatusLog, Long> {

    @EntityGraph(attributePaths = {"operator"})
    List<OrderStatusLog> findByOrderOrderIdInOrderByCreateTimeAsc(List<Long> orderIds);
}
