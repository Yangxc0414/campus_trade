package com.campus.trade.repository;

import com.campus.trade.model.TradeOrder;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TradeOrderRepository extends JpaRepository<TradeOrder, Long> {

    @Query("""
        SELECT DISTINCT o
        FROM TradeOrder o
        LEFT JOIN FETCH o.buyer
        LEFT JOIN FETCH o.items items
        LEFT JOIN FETCH items.product product
        LEFT JOIN FETCH product.seller
        LEFT JOIN FETCH product.category
        WHERE o.buyer.userId = :buyerId
        ORDER BY o.orderTime DESC
        """)
    List<TradeOrder> findBuyerOrders(@Param("buyerId") Long buyerId);

    @Query("""
        SELECT DISTINCT o
        FROM TradeOrder o
        LEFT JOIN FETCH o.buyer
        LEFT JOIN FETCH o.items items
        LEFT JOIN FETCH items.product product
        LEFT JOIN FETCH product.seller
        LEFT JOIN FETCH product.category
        WHERE product.seller.userId = :sellerId
        ORDER BY o.orderTime DESC
        """)
    List<TradeOrder> findSellerOrders(@Param("sellerId") Long sellerId);

    @Query("""
        SELECT DISTINCT o
        FROM TradeOrder o
        LEFT JOIN FETCH o.buyer
        LEFT JOIN FETCH o.items items
        LEFT JOIN FETCH items.product product
        LEFT JOIN FETCH product.seller
        LEFT JOIN FETCH product.category
        ORDER BY o.orderTime DESC
        """)
    List<TradeOrder> findAllDetailed();

    @Query("""
        SELECT DISTINCT o
        FROM TradeOrder o
        LEFT JOIN FETCH o.buyer
        LEFT JOIN FETCH o.items items
        LEFT JOIN FETCH items.product product
        LEFT JOIN FETCH product.seller
        LEFT JOIN FETCH product.category
        WHERE o.orderId = :orderId
        """)
    Optional<TradeOrder> findDetailedById(@Param("orderId") Long orderId);

    @Query("""
        SELECT o.buyer.userId, o.buyer.username, COALESCE(SUM(o.totalPrice), 0)
        FROM TradeOrder o
        WHERE o.orderStatus <> '已取消'
        GROUP BY o.buyer.userId, o.buyer.username
        ORDER BY COALESCE(SUM(o.totalPrice), 0) DESC
        """)
    List<Object[]> userTradeRanking();

    @Query("""
        SELECT CASE WHEN COUNT(o) > 0 THEN true ELSE false END
        FROM TradeOrder o
        JOIN o.items item
        WHERE o.buyer.userId = :buyerId
          AND item.product.productId = :productId
          AND o.orderStatus = '已完成'
        """)
    boolean hasCompletedPurchase(@Param("buyerId") Long buyerId, @Param("productId") Long productId);

    @Query("""
        SELECT COALESCE(SUM(o.totalPrice), 0)
        FROM TradeOrder o
        WHERE o.orderStatus <> '已取消'
        """)
    BigDecimal totalTradeAmount();

    long countByBuyerUserId(Long buyerId);

    long countByBuyerUserIdAndOrderStatus(Long buyerId, String orderStatus);

    @Query("""
        SELECT COUNT(DISTINCT o.orderId)
        FROM TradeOrder o
        JOIN o.items item
        WHERE item.product.seller.userId = :sellerId
        """)
    long countSellerOrders(@Param("sellerId") Long sellerId);

    long countByOrderStatus(String orderStatus);
}
