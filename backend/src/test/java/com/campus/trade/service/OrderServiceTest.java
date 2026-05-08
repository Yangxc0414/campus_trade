package com.campus.trade.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.OrderDtos;
import com.campus.trade.model.OrderItem;
import com.campus.trade.model.Product;
import com.campus.trade.model.TradeOrder;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.TradeOrderRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private TradeOrderRepository tradeOrderRepository;

    @Mock
    private ProductService productService;

    @Mock
    private OrderStatusLogService orderStatusLogService;

    @Mock
    private UserNotificationService userNotificationService;

    @InjectMocks
    private OrderService orderService;

    @Test
    void buyerCreatesOrderAsPendingPayment() {
        UserInfo buyer = user(101L, "buyer101");
        UserInfo seller = user(102L, "seller102");
        Product product = buildProduct(801L, seller);
        OrderDtos.CreateOrderRequest request = new OrderDtos.CreateOrderRequest();
        request.setProductId(product.getProductId());
        request.setQuantity(2);
        request.setRemark("library gate");

        ReflectionTestUtils.setField(orderService, "pendingTimeoutMinutes", 1L);
        when(tradeOrderRepository.findExpiredPendingOrders(eq(StatusValues.ORDER_PENDING), any(LocalDateTime.class)))
            .thenReturn(List.of());
        when(productService.requireProductForUpdate(product.getProductId())).thenReturn(product);
        when(productService.isSaleListing(product)).thenReturn(true);
        when(tradeOrderRepository.save(any(TradeOrder.class))).thenAnswer(invocation -> {
            TradeOrder saved = invocation.getArgument(0);
            saved.setOrderId(701L);
            saved.setOrderTime(LocalDateTime.of(2026, 4, 27, 8, 0));
            saved.getItems().forEach(item -> item.setItemId(1701L));
            return saved;
        });
        when(orderStatusLogService.listLogsByOrderIds(any())).thenReturn(Map.of());

        OrderDtos.OrderView view = orderService.createOrder(buyer, request);

        assertThat(view.orderStatus()).isEqualTo(StatusValues.ORDER_PENDING);
        assertThat(view.totalPrice()).isEqualByComparingTo("376.00");
        assertThat(view.expireTime()).isNotNull();
        assertThat(view.buyerCanPay()).isTrue();
        assertThat(view.buyerCanCancel()).isTrue();
        verify(productService).reserveQuantity(product, 2, buyer);
        verify(orderStatusLogService).record(
            any(TradeOrder.class),
            eq(buyer),
            eq("CREATE"),
            isNull(),
            eq(StatusValues.ORDER_PENDING),
            anyString()
        );
    }

    @Test
    void buyerPaysPendingOrderAndStatusBecomesPaid() {
        UserInfo buyer = user(111L, "buyer111");
        UserInfo seller = user(112L, "seller112");
        TradeOrder order = buildPendingOrder(711L, buyer, seller, LocalDateTime.now().plusMinutes(5));

        when(tradeOrderRepository.findExpiredPendingOrders(eq(StatusValues.ORDER_PENDING), any(LocalDateTime.class)))
            .thenReturn(List.of());
        when(tradeOrderRepository.findLockedDetailedById(order.getOrderId())).thenReturn(Optional.of(order));
        when(tradeOrderRepository.save(order)).thenAnswer(invocation -> invocation.getArgument(0));
        when(orderStatusLogService.listLogsByOrderIds(List.of(order.getOrderId()))).thenReturn(Map.of());

        OrderDtos.OrderView view = orderService.payOrder(order.getOrderId(), buyer);

        assertThat(view.orderStatus()).isEqualTo(StatusValues.ORDER_PAID);
        assertThat(view.expireTime()).isNull();
        assertThat(view.buyerCanRequestCancel()).isTrue();
        verify(orderStatusLogService).record(
            eq(order),
            eq(buyer),
            eq("PAY"),
            eq(StatusValues.ORDER_PENDING),
            eq(StatusValues.ORDER_PAID),
            anyString()
        );
    }

    @Test
    void buyerCancelsPendingOrderAndInventoryIsReleased() {
        UserInfo buyer = user(121L, "buyer121");
        UserInfo seller = user(122L, "seller122");
        TradeOrder order = buildPendingOrder(721L, buyer, seller, LocalDateTime.now().plusMinutes(5));
        Product product = order.getItems().iterator().next().getProduct();

        when(tradeOrderRepository.findExpiredPendingOrders(eq(StatusValues.ORDER_PENDING), any(LocalDateTime.class)))
            .thenReturn(List.of());
        when(tradeOrderRepository.findLockedDetailedById(order.getOrderId())).thenReturn(Optional.of(order));
        when(productService.requireProductForUpdate(product.getProductId())).thenReturn(product);
        when(tradeOrderRepository.save(order)).thenAnswer(invocation -> invocation.getArgument(0));
        when(orderStatusLogService.listLogsByOrderIds(List.of(order.getOrderId()))).thenReturn(Map.of());

        OrderDtos.OrderView view = orderService.cancelOrder(order.getOrderId(), buyer);

        assertThat(view.orderStatus()).isEqualTo(StatusValues.ORDER_CANCELLED);
        assertThat(view.expireTime()).isNull();
        verify(productService).releaseReservedQuantity(product, 1, buyer);
        verify(orderStatusLogService).record(
            eq(order),
            eq(buyer),
            eq("CANCEL"),
            eq(StatusValues.ORDER_PENDING),
            eq(StatusValues.ORDER_CANCELLED),
            anyString()
        );
    }

    @Test
    void buyerRequestsCancelForPaidOrderAndStatusStaysPaid() {
        UserInfo buyer = user(131L, "buyer131");
        UserInfo seller = user(132L, "seller132");
        TradeOrder order = buildPaidOrder(731L, buyer, seller);

        when(tradeOrderRepository.findExpiredPendingOrders(eq(StatusValues.ORDER_PENDING), any(LocalDateTime.class)))
            .thenReturn(List.of());
        when(tradeOrderRepository.findLockedDetailedById(order.getOrderId())).thenReturn(Optional.of(order));
        when(orderStatusLogService.listLogsByOrderIds(List.of(order.getOrderId())))
            .thenReturn(Map.of())
            .thenReturn(Map.of(order.getOrderId(), List.of(requestCancelLog(41L, buyer))));

        OrderDtos.OrderView view = orderService.requestCancel(order.getOrderId(), buyer);

        assertThat(view.orderStatus()).isEqualTo(StatusValues.ORDER_PAID);
        assertThat(view.hasPendingCancelRequest()).isTrue();
        assertThat(view.buyerCanRequestCancel()).isFalse();
        verify(orderStatusLogService).record(
            order,
            buyer,
            "REQUEST_CANCEL",
            StatusValues.ORDER_PAID,
            StatusValues.ORDER_PAID,
            "\u4e70\u5bb6\u7533\u8bf7\u53d6\u6d88\u5df2\u652f\u4ed8\u8ba2\u5355\uff0c\u7b49\u5f85\u5356\u5bb6\u786e\u8ba4"
        );
    }

    @Test
    void sellerApprovesCancelRequestAndOrderIsCancelled() {
        UserInfo buyer = user(141L, "buyer141");
        UserInfo seller = user(142L, "seller142");
        TradeOrder order = buildPaidOrder(741L, buyer, seller);
        Product product = order.getItems().iterator().next().getProduct();

        when(tradeOrderRepository.findExpiredPendingOrders(eq(StatusValues.ORDER_PENDING), any(LocalDateTime.class)))
            .thenReturn(List.of());
        when(tradeOrderRepository.findLockedDetailedById(order.getOrderId())).thenReturn(Optional.of(order));
        when(orderStatusLogService.listLogsByOrderIds(List.of(order.getOrderId())))
            .thenReturn(Map.of(order.getOrderId(), List.of(requestCancelLog(51L, buyer))))
            .thenReturn(Map.of(order.getOrderId(), List.of(
                requestCancelLog(51L, buyer),
                approveCancelLog(52L, seller)
            )));
        when(productService.requireProductForUpdate(product.getProductId())).thenReturn(product);
        when(tradeOrderRepository.save(order)).thenAnswer(invocation -> invocation.getArgument(0));

        OrderDtos.OrderView view = orderService.approveCancelRequest(order.getOrderId(), seller);

        assertThat(view.orderStatus()).isEqualTo(StatusValues.ORDER_CANCELLED);
        assertThat(view.expireTime()).isNull();
        assertThat(view.hasPendingCancelRequest()).isFalse();
        verify(productService).releaseReservedQuantity(product, 1, seller);
        verify(orderStatusLogService).record(
            order,
            seller,
            "APPROVE_CANCEL",
            StatusValues.ORDER_PAID,
            StatusValues.ORDER_CANCELLED,
            "\u5356\u5bb6\u5df2\u540c\u610f\u53d6\u6d88\u7533\u8bf7\uff0c\u8ba2\u5355\u5df2\u53d6\u6d88"
        );
    }

    @Test
    void sellerRejectsCancelRequestAndOrderStaysPaid() {
        UserInfo buyer = user(151L, "buyer151");
        UserInfo seller = user(152L, "seller152");
        TradeOrder order = buildPaidOrder(751L, buyer, seller);

        when(tradeOrderRepository.findExpiredPendingOrders(eq(StatusValues.ORDER_PENDING), any(LocalDateTime.class)))
            .thenReturn(List.of());
        when(tradeOrderRepository.findLockedDetailedById(order.getOrderId())).thenReturn(Optional.of(order));
        when(orderStatusLogService.listLogsByOrderIds(List.of(order.getOrderId())))
            .thenReturn(Map.of(order.getOrderId(), List.of(requestCancelLog(61L, buyer))))
            .thenReturn(Map.of(order.getOrderId(), List.of(
                requestCancelLog(61L, buyer),
                rejectCancelLog(62L, seller)
            )));

        OrderDtos.OrderView view = orderService.rejectCancelRequest(order.getOrderId(), seller);

        assertThat(view.orderStatus()).isEqualTo(StatusValues.ORDER_PAID);
        assertThat(view.hasPendingCancelRequest()).isFalse();
        assertThat(view.sellerCanApproveCancel()).isFalse();
        assertThat(view.sellerCanRejectCancel()).isFalse();
        verify(orderStatusLogService).record(
            order,
            seller,
            "REJECT_CANCEL",
            StatusValues.ORDER_PAID,
            StatusValues.ORDER_PAID,
            "\u5356\u5bb6\u6682\u672a\u540c\u610f\u53d6\u6d88\uff0c\u8bf7\u7ee7\u7eed\u534f\u5546\u4ea4\u6613"
        );
    }

    @Test
    void systemAutoCancelsExpiredPendingOrderAndReleasesInventory() {
        UserInfo buyer = user(161L, "buyer161");
        UserInfo seller = user(162L, "seller162");
        TradeOrder order = buildPendingOrder(761L, buyer, seller, LocalDateTime.now().minusSeconds(1));
        Product product = order.getItems().iterator().next().getProduct();

        when(tradeOrderRepository.findExpiredPendingOrders(eq(StatusValues.ORDER_PENDING), any(LocalDateTime.class)))
            .thenReturn(List.of(order));
        when(productService.requireProductForUpdate(product.getProductId())).thenReturn(product);
        when(tradeOrderRepository.save(order)).thenAnswer(invocation -> invocation.getArgument(0));

        int releasedCount = orderService.releaseExpiredPendingOrders();

        assertThat(releasedCount).isEqualTo(1);
        assertThat(order.getOrderStatus()).isEqualTo(StatusValues.ORDER_CANCELLED);
        assertThat(order.getExpireTime()).isNull();
        verify(productService).releaseReservedQuantity(product, 1, null);
        verify(orderStatusLogService).record(
            eq(order),
            isNull(),
            eq("AUTO_CANCEL"),
            eq(StatusValues.ORDER_PENDING),
            eq(StatusValues.ORDER_CANCELLED),
            anyString()
        );
    }

    @Test
    void cancelPaidOrderRequiresRefundRequestFlow() {
        UserInfo buyer = UserInfo.builder()
            .userId(11L)
            .username("张同学")
            .role(StatusValues.ROLE_USER)
            .build();
        TradeOrder order = buildPaidOrder(301L, buyer, buyer);

        when(tradeOrderRepository.findExpiredPendingOrders(eq(StatusValues.ORDER_PENDING), any(LocalDateTime.class)))
            .thenReturn(List.of());
        when(tradeOrderRepository.findLockedDetailedById(order.getOrderId())).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.cancelOrder(order.getOrderId(), buyer))
            .isInstanceOf(ApiException.class)
            .satisfies(exception -> {
                ApiException apiException = (ApiException) exception;
                assertThat(apiException.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(apiException.getMessage()).contains("取消申请");
            });
    }

    @Test
    void sellerCannotMarkDeliveredTwice() {
        UserInfo seller = UserInfo.builder()
            .userId(21L)
            .username("李同学")
            .role(StatusValues.ROLE_USER)
            .build();
        UserInfo buyer = UserInfo.builder()
            .userId(22L)
            .username("王同学")
            .role(StatusValues.ROLE_USER)
            .build();
        TradeOrder order = buildPaidOrder(302L, buyer, seller);

        when(tradeOrderRepository.findExpiredPendingOrders(eq(StatusValues.ORDER_PENDING), any(LocalDateTime.class)))
            .thenReturn(List.of());
        when(tradeOrderRepository.findLockedDetailedById(order.getOrderId())).thenReturn(Optional.of(order));
        when(orderStatusLogService.listLogsByOrderIds(List.of(order.getOrderId()))).thenReturn(java.util.Map.of(
            order.getOrderId(),
            List.of(new OrderDtos.OrderStatusLogView(
                1L,
                "SELLER_DELIVERED",
                StatusValues.ORDER_PAID,
                StatusValues.ORDER_PAID,
                "卖家已确认交付",
                LocalDateTime.of(2026, 4, 19, 10, 0),
                seller.getUserId(),
                seller.getUsername()
            ))
        ));

        assertThatThrownBy(() -> orderService.markDelivered(order.getOrderId(), seller))
            .isInstanceOf(ApiException.class)
            .satisfies(exception -> {
                ApiException apiException = (ApiException) exception;
                assertThat(apiException.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(apiException.getMessage()).contains("无需重复操作");
            });
    }

    @Test
    void sellerCanMarkDeliveredOnceAndViewShowsDeliveredFlag() {
        UserInfo seller = UserInfo.builder()
            .userId(31L)
            .username("周同学")
            .role(StatusValues.ROLE_USER)
            .build();
        UserInfo buyer = UserInfo.builder()
            .userId(32L)
            .username("吴同学")
            .role(StatusValues.ROLE_USER)
            .build();
        TradeOrder order = buildPaidOrder(303L, buyer, seller);

        when(tradeOrderRepository.findExpiredPendingOrders(eq(StatusValues.ORDER_PENDING), any(LocalDateTime.class)))
            .thenReturn(List.of());
        when(tradeOrderRepository.findLockedDetailedById(order.getOrderId())).thenReturn(Optional.of(order));
        when(orderStatusLogService.listLogsByOrderIds(List.of(order.getOrderId())))
            .thenReturn(java.util.Map.of())
            .thenReturn(java.util.Map.of(
                order.getOrderId(),
                List.of(new OrderDtos.OrderStatusLogView(
                    2L,
                    "SELLER_DELIVERED",
                    StatusValues.ORDER_PAID,
                    StatusValues.ORDER_PAID,
                    "卖家已确认交付",
                    LocalDateTime.of(2026, 4, 19, 11, 0),
                    seller.getUserId(),
                    seller.getUsername()
                ))
            ));

        OrderDtos.OrderView view = orderService.markDelivered(order.getOrderId(), seller);

        assertThat(view.sellerMarkedDelivered()).isTrue();
        assertThat(view.sellerCanMarkDelivered()).isFalse();
        verify(orderStatusLogService).record(
            order,
            seller,
            "SELLER_DELIVERED",
            StatusValues.ORDER_PAID,
            StatusValues.ORDER_PAID,
            "卖家已确认交付，等待买家确认完成"
        );
    }

    @Test
    void buyerViewDoesNotExposeCompleteActionBeforeSellerDelivery() {
        UserInfo seller = UserInfo.builder()
            .userId(41L)
            .username("seller41")
            .role(StatusValues.ROLE_USER)
            .build();
        UserInfo buyer = UserInfo.builder()
            .userId(42L)
            .username("buyer42")
            .role(StatusValues.ROLE_USER)
            .build();
        TradeOrder order = buildPaidOrder(304L, buyer, seller);

        when(tradeOrderRepository.findExpiredPendingOrders(eq(StatusValues.ORDER_PENDING), any(LocalDateTime.class)))
            .thenReturn(List.of());
        when(tradeOrderRepository.findBuyerOrders(buyer.getUserId())).thenReturn(List.of(order));
        when(orderStatusLogService.listLogsByOrderIds(List.of(order.getOrderId()))).thenReturn(java.util.Map.of());

        OrderDtos.OrderView view = orderService.buyerOrders(buyer).get(0);

        assertThat(view.buyerCanComplete()).isFalse();
        assertThat(view.sellerMarkedDelivered()).isFalse();
    }

    @Test
    void buyerCannotCompleteBeforeSellerMarksDelivered() {
        UserInfo seller = UserInfo.builder()
            .userId(51L)
            .username("seller51")
            .role(StatusValues.ROLE_USER)
            .build();
        UserInfo buyer = UserInfo.builder()
            .userId(52L)
            .username("buyer52")
            .role(StatusValues.ROLE_USER)
            .build();
        TradeOrder order = buildPaidOrder(305L, buyer, seller);

        when(tradeOrderRepository.findExpiredPendingOrders(eq(StatusValues.ORDER_PENDING), any(LocalDateTime.class)))
            .thenReturn(List.of());
        when(tradeOrderRepository.findLockedDetailedById(order.getOrderId())).thenReturn(Optional.of(order));
        when(orderStatusLogService.listLogsByOrderIds(List.of(order.getOrderId()))).thenReturn(java.util.Map.of());

        assertThatThrownBy(() -> orderService.completeOrder(order.getOrderId(), buyer))
            .isInstanceOf(ApiException.class)
            .satisfies(exception -> {
                ApiException apiException = (ApiException) exception;
                assertThat(apiException.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(apiException.getMessage()).contains("\u4ea4\u4ed8");
            });
    }

    @Test
    void buyerCanCompleteAfterSellerMarksDelivered() {
        UserInfo seller = UserInfo.builder()
            .userId(61L)
            .username("seller61")
            .role(StatusValues.ROLE_USER)
            .build();
        UserInfo buyer = UserInfo.builder()
            .userId(62L)
            .username("buyer62")
            .role(StatusValues.ROLE_USER)
            .build();
        TradeOrder order = buildPaidOrder(306L, buyer, seller);
        OrderItem item = order.getItems().iterator().next();
        Product product = item.getProduct();
        java.util.Map<Long, List<OrderDtos.OrderStatusLogView>> deliveredLogs = java.util.Map.of(
            order.getOrderId(),
            List.of(deliveredLog(3L, seller))
        );

        when(tradeOrderRepository.findExpiredPendingOrders(eq(StatusValues.ORDER_PENDING), any(LocalDateTime.class)))
            .thenReturn(List.of());
        when(tradeOrderRepository.findBuyerOrders(buyer.getUserId())).thenReturn(List.of(order));
        when(tradeOrderRepository.findLockedDetailedById(order.getOrderId())).thenReturn(Optional.of(order));
        when(tradeOrderRepository.save(order)).thenAnswer(invocation -> invocation.getArgument(0));
        when(orderStatusLogService.listLogsByOrderIds(List.of(order.getOrderId()))).thenReturn(deliveredLogs);
        when(productService.requireProductForUpdate(product.getProductId())).thenReturn(product);

        OrderDtos.OrderView buyerView = orderService.buyerOrders(buyer).get(0);
        OrderDtos.OrderView completedView = orderService.completeOrder(order.getOrderId(), buyer);

        assertThat(buyerView.buyerCanComplete()).isTrue();
        assertThat(completedView.orderStatus()).isEqualTo(StatusValues.ORDER_FINISHED);
        verify(productService).completeSale(product, item.getQuantity(), buyer);
        verify(orderStatusLogService).record(
            eq(order),
            eq(buyer),
            eq("COMPLETE"),
            eq(StatusValues.ORDER_PAID),
            eq(StatusValues.ORDER_FINISHED),
            anyString()
        );
    }

    private UserInfo user(Long userId, String username) {
        return UserInfo.builder()
            .userId(userId)
            .username(username)
            .role(StatusValues.ROLE_USER)
            .build();
    }

    private Product buildProduct(Long productId, UserInfo seller) {
        return Product.builder()
            .productId(productId)
            .productName("test product")
            .price(new BigDecimal("188.00"))
            .seller(seller)
            .status(StatusValues.PRODUCT_ON_SALE)
            .listingType(StatusValues.PRODUCT_LISTING_SALE)
            .totalQuantity(5)
            .reservedQuantity(0)
            .soldQuantity(0)
            .build();
    }

    private TradeOrder buildPendingOrder(Long orderId, UserInfo buyer, UserInfo seller, LocalDateTime expireTime) {
        Product product = buildProduct(orderId + 1000, seller);
        product.setReservedQuantity(1);
        TradeOrder order = TradeOrder.builder()
            .orderId(orderId)
            .buyer(buyer)
            .orderStatus(StatusValues.ORDER_PENDING)
            .orderTime(LocalDateTime.of(2026, 4, 27, 8, 0))
            .expireTime(expireTime)
            .totalPrice(product.getPrice())
            .build();
        OrderItem item = OrderItem.builder()
            .itemId(orderId + 2000)
            .order(order)
            .product(product)
            .quantity(1)
            .price(product.getPrice())
            .build();
        order.getItems().add(item);
        return order;
    }

    private OrderDtos.OrderStatusLogView requestCancelLog(Long logId, UserInfo buyer) {
        return new OrderDtos.OrderStatusLogView(
            logId,
            "REQUEST_CANCEL",
            StatusValues.ORDER_PAID,
            StatusValues.ORDER_PAID,
            "buyer requested cancel",
            LocalDateTime.of(2026, 4, 27, 8, 10),
            buyer.getUserId(),
            buyer.getUsername()
        );
    }

    private OrderDtos.OrderStatusLogView rejectCancelLog(Long logId, UserInfo seller) {
        return new OrderDtos.OrderStatusLogView(
            logId,
            "REJECT_CANCEL",
            StatusValues.ORDER_PAID,
            StatusValues.ORDER_PAID,
            "seller rejected cancel",
            LocalDateTime.of(2026, 4, 27, 8, 20),
            seller.getUserId(),
            seller.getUsername()
        );
    }

    private OrderDtos.OrderStatusLogView approveCancelLog(Long logId, UserInfo seller) {
        return new OrderDtos.OrderStatusLogView(
            logId,
            "APPROVE_CANCEL",
            StatusValues.ORDER_PAID,
            StatusValues.ORDER_CANCELLED,
            "seller approved cancel",
            LocalDateTime.of(2026, 4, 27, 8, 20),
            seller.getUserId(),
            seller.getUsername()
        );
    }

    private OrderDtos.OrderStatusLogView deliveredLog(Long logId, UserInfo seller) {
        return new OrderDtos.OrderStatusLogView(
            logId,
            "SELLER_DELIVERED",
            StatusValues.ORDER_PAID,
            StatusValues.ORDER_PAID,
            "seller delivered",
            LocalDateTime.of(2026, 4, 19, 11, 0),
            seller.getUserId(),
            seller.getUsername()
        );
    }

    private TradeOrder buildPaidOrder(Long orderId, UserInfo buyer, UserInfo seller) {
        Product product = Product.builder()
            .productId(orderId + 1000)
            .productName("二手显示器")
            .price(new BigDecimal("188.00"))
            .seller(seller)
            .status(StatusValues.PRODUCT_ON_SALE)
            .listingType(StatusValues.PRODUCT_LISTING_SALE)
            .totalQuantity(1)
            .reservedQuantity(0)
            .soldQuantity(0)
            .build();
        TradeOrder order = TradeOrder.builder()
            .orderId(orderId)
            .buyer(buyer)
            .orderStatus(StatusValues.ORDER_PAID)
            .orderTime(LocalDateTime.of(2026, 4, 19, 9, 30))
            .totalPrice(new BigDecimal("188.00"))
            .build();
        OrderItem item = OrderItem.builder()
            .itemId(orderId + 2000)
            .order(order)
            .product(product)
            .quantity(1)
            .price(product.getPrice())
            .build();
        order.getItems().add(item);
        return order;
    }
}
