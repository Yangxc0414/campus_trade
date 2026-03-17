package com.campus.trade.repository;

import com.campus.trade.model.OrderItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    @Query("""
        SELECT p.productId, p.productName, COUNT(oi.itemId)
        FROM Product p
        LEFT JOIN OrderItem oi ON p.productId = oi.product.productId
        GROUP BY p.productId, p.productName, p.createTime
        ORDER BY COUNT(oi.itemId) DESC, p.createTime DESC
        """)
    List<Object[]> hotProducts();

    @Query("""
        SELECT p.category.categoryId, p.category.categoryName, COUNT(oi.itemId)
        FROM OrderItem oi
        JOIN oi.product p
        GROUP BY p.category.categoryId, p.category.categoryName
        ORDER BY COUNT(oi.itemId) DESC
        """)
    List<Object[]> categorySales();
}
