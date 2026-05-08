package com.campus.trade.repository;

import com.campus.trade.model.OrderItem;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    long countByProductProductId(Long productId);

    @Query("""
        SELECT DISTINCT oi.order.orderId
        FROM OrderItem oi
        WHERE oi.product.productId = :productId
        """)
    List<Long> findOrderIdsByProductId(@Param("productId") Long productId);

    @Modifying
    @Query("""
        DELETE FROM OrderItem oi
        WHERE oi.order.orderId IN :orderIds
        """)
    void deleteByOrderIds(@Param("orderIds") Collection<Long> orderIds);

    @Query("""
        SELECT p.productId, p.productName, COALESCE(SUM(oi.quantity), 0)
        FROM Product p
        LEFT JOIN OrderItem oi ON p.productId = oi.product.productId
        GROUP BY p.productId, p.productName, p.createTime
        ORDER BY COALESCE(SUM(oi.quantity), 0) DESC, p.createTime DESC
        """)
    List<Object[]> hotProducts();

    @Query("""
        SELECT p.category.categoryId, p.category.categoryName, COALESCE(SUM(oi.quantity), 0)
        FROM OrderItem oi
        JOIN oi.product p
        GROUP BY p.category.categoryId, p.category.categoryName
        ORDER BY COALESCE(SUM(oi.quantity), 0) DESC
        """)
    List<Object[]> categorySales();
}
