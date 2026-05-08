package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.OrderDtos;
import com.campus.trade.model.OrderItem;
import com.campus.trade.model.Product;
import com.campus.trade.model.TradeOrder;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.TradeOrderRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final TradeOrderRepository tradeOrderRepository;
    private final ProductService productService;
    private final OrderStatusLogService orderStatusLogService;
    private final UserNotificationService userNotificationService;

    @Value("${app.orders.pending-timeout-minutes:30}")
    private long pendingTimeoutMinutes;

    @Transactional
    public OrderDtos.OrderView createOrder(UserInfo currentUser, OrderDtos.CreateOrderRequest request) {
        ensureAuthenticated(currentUser);
        releaseExpiredPendingOrders();

        int quantity = request.getQuantity() == null ? 1 : request.getQuantity();
        Product product = productService.requireProductForUpdate(request.getProductId());
        validateOrderCreation(product, currentUser, quantity);

        TradeOrder saved = createOrderInternal(
            currentUser,
            product,
            quantity,
            product.getPrice(),
            normalizeRemark(request.getRemark()),
            currentUser,
            "买家创建订单"
        );
        OrderItem item = primaryItem(saved);
        notifySellerOrderCreated(saved, item);
        return toViews(List.of(saved), currentUser).get(0);
    }

    @Transactional
    public TradeOrder createNegotiatedOrder(UserInfo currentUser,
                                            UserInfo buyer,
                                            Product product,
                                            BigDecimal unitPrice,
                                            int quantity,
                                            String remark) {
        ensureAuthenticated(currentUser);
        if (buyer == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "议价订单缺少买家信息");
        }
        releaseExpiredPendingOrders();
        Product lockedProduct = productService.requireProductForUpdate(product.getProductId());
        validateOrderCreation(lockedProduct, buyer, quantity);
        BigDecimal normalizedPrice = normalizeUnitPrice(unitPrice);

        TradeOrder saved = createOrderInternal(
            buyer,
            lockedProduct,
            quantity,
            normalizedPrice,
            normalizeRemark(remark),
            currentUser,
            "聊天议价确认创建订单"
        );
        OrderItem item = primaryItem(saved);
        if (!lockedProduct.getSeller().getUserId().equals(currentUser.getUserId())) {
            notifySellerOrderCreated(saved, item);
        }
        if (!buyer.getUserId().equals(currentUser.getUserId())) {
            notifyBuyerNegotiatedOrderCreated(saved, item);
        }
        return saved;
    }

    @Transactional
    public List<OrderDtos.OrderView> buyerOrders(UserInfo currentUser) {
        ensureAuthenticated(currentUser);
        releaseExpiredPendingOrders();
        return toViews(tradeOrderRepository.findBuyerOrders(currentUser.getUserId()), currentUser);
    }

    @Transactional
    public List<OrderDtos.OrderView> sellerOrders(UserInfo currentUser) {
        ensureAuthenticated(currentUser);
        releaseExpiredPendingOrders();
        return toViews(tradeOrderRepository.findSellerOrders(currentUser.getUserId()), currentUser);
    }

    @Transactional
    public List<OrderDtos.OrderView> allOrders() {
        return allOrders(null, null, null, null);
    }

    @Transactional
    public List<OrderDtos.OrderView> allOrders(String keyword, String status, String sortBy, String sortDir) {
        return allOrders(keyword, status, sortBy, sortDir, null, null);
    }

    @Transactional
    public List<OrderDtos.OrderView> allOrders(String keyword,
                                               String status,
                                               String sortBy,
                                               String sortDir,
                                               LocalDateTime startTime,
                                               LocalDateTime endTime) {
        releaseExpiredPendingOrders();
        TimeRangeFilterSupport.validate(startTime, endTime);
        String normalizedKeyword = keyword == null ? null : keyword.trim().toLowerCase();
        String normalizedStatus = status == null ? null : status.trim();
        return toViews(tradeOrderRepository.findAllDetailed(), null).stream()
            .filter(order -> normalizedStatus == null || normalizedStatus.isBlank() || normalizedStatus.equals(order.orderStatus()))
            .filter(order -> matchesOrderKeyword(order, normalizedKeyword))
            .filter(order -> matchesOrderTime(order, startTime, endTime))
            .sorted(orderComparator(sortBy, sortDir))
            .toList();
    }

    @Transactional
    public OrderDtos.OrderView payOrder(Long orderId, UserInfo currentUser) {
        releaseExpiredPendingOrders();
        TradeOrder order = requireLockedOrder(orderId);
        ensureBuyerOrAdmin(order, currentUser);
        if (!StatusValues.ORDER_PENDING.equals(order.getOrderStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "当前订单状态不可支付");
        }
        if (isExpiredPending(order)) {
            cancelOrderInternal(order, null, "AUTO_CANCEL", "待支付超时，系统自动取消订单并释放库存");
            throw new ApiException(HttpStatus.BAD_REQUEST, "订单支付超时，已自动取消，请重新下单");
        }

        String previousStatus = order.getOrderStatus();
        order.setOrderStatus(StatusValues.ORDER_PAID);
        order.setExpireTime(null);
        TradeOrder saved = tradeOrderRepository.save(order);
        orderStatusLogService.record(saved, currentUser, "PAY", previousStatus, saved.getOrderStatus(), "订单支付成功");
        notifySellerOrderPaid(saved);
        return toViews(List.of(saved), currentUser).get(0);
    }

    @Transactional
    public OrderDtos.OrderView cancelOrder(Long orderId, UserInfo currentUser) {
        releaseExpiredPendingOrders();
        TradeOrder order = requireLockedOrder(orderId);
        ensureBuyerOrAdmin(order, currentUser);
        if (!StatusValues.ORDER_PENDING.equals(order.getOrderStatus())) {
            if (StatusValues.ORDER_PAID.equals(order.getOrderStatus())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "\u5df2\u652f\u4ed8\u8ba2\u5355\u8bf7\u5148\u53d1\u8d77\u53d6\u6d88\u7533\u8bf7\uff0c\u6309\u9000\u6b3e\u6d41\u7a0b\u5904\u7406");
            }
            throw new ApiException(HttpStatus.BAD_REQUEST, "\u5f53\u524d\u8ba2\u5355\u72b6\u6001\u4e0d\u652f\u6301\u76f4\u63a5\u53d6\u6d88");
        }
        if (StatusValues.ORDER_FINISHED.equals(order.getOrderStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "已完成订单不能取消");
        }
        if (StatusValues.ORDER_CANCELLED.equals(order.getOrderStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "订单已取消");
        }

        TradeOrder saved = cancelOrderInternal(order, currentUser, "CANCEL", "订单已取消");
        return toViews(List.of(saved), currentUser).get(0);
    }

    @Transactional
    public OrderDtos.OrderView requestCancel(Long orderId, UserInfo currentUser) {
        releaseExpiredPendingOrders();
        TradeOrder order = requireLockedOrder(orderId);
        ensureBuyerOrAdmin(order, currentUser);
        if (StatusValues.ORDER_FINISHED.equals(order.getOrderStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "\u5df2\u5b8c\u6210\u8ba2\u5355\u4e0d\u80fd\u53d1\u8d77\u53d6\u6d88\u7533\u8bf7");
        }
        if (StatusValues.ORDER_CANCELLED.equals(order.getOrderStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "\u8ba2\u5355\u5df2\u53d6\u6d88");
        }
        if (!StatusValues.ORDER_PAID.equals(order.getOrderStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "\u4ec5\u5df2\u652f\u4ed8\u8ba2\u5355\u652f\u6301\u53d1\u8d77\u53d6\u6d88\u7533\u8bf7");
        }
        if (hasPendingCancelRequest(order)) {
            throw new ApiException(HttpStatus.CONFLICT, "\u5f53\u524d\u8ba2\u5355\u5df2\u6709\u5f85\u5904\u7406\u7684\u53d6\u6d88\u7533\u8bf7");
        }

        orderStatusLogService.record(
            order,
            currentUser,
            "REQUEST_CANCEL",
            order.getOrderStatus(),
            order.getOrderStatus(),
            "\u4e70\u5bb6\u7533\u8bf7\u53d6\u6d88\u5df2\u652f\u4ed8\u8ba2\u5355\uff0c\u7b49\u5f85\u5356\u5bb6\u786e\u8ba4"
        );
        notifySellerCancelRequested(order, currentUser);
        return toViews(List.of(order), currentUser).get(0);
    }

    @Transactional
    public OrderDtos.OrderView approveCancelRequest(Long orderId, UserInfo currentUser) {
        releaseExpiredPendingOrders();
        TradeOrder order = requireLockedOrder(orderId);
        ensureSellerOrAdmin(order, currentUser);
        ensurePendingCancelRequest(order);

        TradeOrder saved = cancelOrderInternal(
            order,
            currentUser,
            "APPROVE_CANCEL",
            "\u5356\u5bb6\u5df2\u540c\u610f\u53d6\u6d88\u7533\u8bf7\uff0c\u8ba2\u5355\u5df2\u53d6\u6d88"
        );
        return toViews(List.of(saved), currentUser).get(0);
    }

    @Transactional
    public OrderDtos.OrderView rejectCancelRequest(Long orderId, UserInfo currentUser) {
        releaseExpiredPendingOrders();
        TradeOrder order = requireLockedOrder(orderId);
        ensureSellerOrAdmin(order, currentUser);
        ensurePendingCancelRequest(order);

        orderStatusLogService.record(
            order,
            currentUser,
            "REJECT_CANCEL",
            order.getOrderStatus(),
            order.getOrderStatus(),
            "\u5356\u5bb6\u6682\u672a\u540c\u610f\u53d6\u6d88\uff0c\u8bf7\u7ee7\u7eed\u534f\u5546\u4ea4\u6613"
        );
        notifyBuyerCancelRejected(order, currentUser);
        return toViews(List.of(order), currentUser).get(0);
    }

    @Transactional
    public OrderDtos.OrderView markDelivered(Long orderId, UserInfo currentUser) {
        releaseExpiredPendingOrders();
        TradeOrder order = requireLockedOrder(orderId);
        ensureSellerOrAdmin(order, currentUser);
        OrderActionState actionState = resolveOrderActionState(order);
        if (!StatusValues.ORDER_PAID.equals(order.getOrderStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "\u4ec5\u5df2\u652f\u4ed8\u8ba2\u5355\u53ef\u6807\u8bb0\u4e3a\u5df2\u4ea4\u4ed8");
        }
        if (actionState.hasPendingCancelRequest()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "\u5f53\u524d\u53d6\u6d88\u7533\u8bf7\u5c1a\u672a\u5904\u7406\uff0c\u8bf7\u5148\u5904\u7406\u540e\u518d\u7ee7\u7eed\u4ea4\u4ed8");
        }
        if (actionState.sellerMarkedDelivered()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "卖家已确认过交付，无需重复操作");
        }

        orderStatusLogService.record(
            order,
            currentUser,
            "SELLER_DELIVERED",
            order.getOrderStatus(),
            order.getOrderStatus(),
            "\u5356\u5bb6\u5df2\u786e\u8ba4\u4ea4\u4ed8\uff0c\u7b49\u5f85\u4e70\u5bb6\u786e\u8ba4\u5b8c\u6210"
        );
        notifyBuyerReadyToComplete(order, currentUser);
        return toViews(List.of(order), currentUser).get(0);
    }

    @Transactional
    public OrderDtos.OrderView completeOrder(Long orderId, UserInfo currentUser) {
        releaseExpiredPendingOrders();
        TradeOrder order = requireLockedOrder(orderId);
        ensureBuyerOrAdmin(order, currentUser);
        OrderActionState actionState = resolveOrderActionState(order);
        if (!StatusValues.ORDER_PAID.equals(order.getOrderStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "仅已支付订单可确认完成");
        }

        if (actionState.hasPendingCancelRequest()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "\u5f53\u524d\u8ba2\u5355\u6b63\u5728\u5904\u7406\u53d6\u6d88\u7533\u8bf7\uff0c\u8bf7\u5148\u7b49\u5f85\u7ed3\u679c");
        }
        if (!actionState.sellerMarkedDelivered()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "\u5356\u5bb6\u786e\u8ba4\u4ea4\u4ed8\u540e\uff0c\u4e70\u5bb6\u624d\u80fd\u786e\u8ba4\u5b8c\u6210");
        }

        order.getItems().forEach(item -> {
            Product product = productService.requireProductForUpdate(item.getProduct().getProductId());
            productService.completeSale(product, item.getQuantity(), currentUser);
        });

        String previousStatus = order.getOrderStatus();
        order.setOrderStatus(StatusValues.ORDER_FINISHED);
        order.setExpireTime(null);
        TradeOrder saved = tradeOrderRepository.save(order);
        orderStatusLogService.record(saved, currentUser, "COMPLETE", previousStatus, saved.getOrderStatus(), "订单已完成");
        notifySellerOrderCompleted(saved);
        return toViews(List.of(saved), currentUser).get(0);
    }

    @Transactional
    public int releaseExpiredPendingOrders() {
        List<TradeOrder> expiredOrders = tradeOrderRepository.findExpiredPendingOrders(
            StatusValues.ORDER_PENDING,
            LocalDateTime.now()
        );
        expiredOrders.forEach(order -> cancelOrderInternal(order, null, "AUTO_CANCEL", "待支付超时，系统自动取消订单并释放库存"));
        return expiredOrders.size();
    }

    private TradeOrder requireLockedOrder(Long orderId) {
        return tradeOrderRepository.findLockedDetailedById(orderId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "订单不存在"));
    }

    private void ensureBuyerOrAdmin(TradeOrder order, UserInfo currentUser) {
        ensureAuthenticated(currentUser);
        boolean permitted = order.getBuyer().getUserId().equals(currentUser.getUserId())
            || StatusValues.ROLE_ADMIN.equals(currentUser.getRole());
        if (!permitted) {
            throw new ApiException(HttpStatus.FORBIDDEN, "没有权限操作该订单");
        }
    }

    private void ensureSellerOrAdmin(TradeOrder order, UserInfo currentUser) {
        ensureAuthenticated(currentUser);
        boolean permitted = order.getItems().stream()
            .map(OrderItem::getProduct)
            .anyMatch(product -> product.getSeller().getUserId().equals(currentUser.getUserId()))
            || StatusValues.ROLE_ADMIN.equals(currentUser.getRole());
        if (!permitted) {
            throw new ApiException(HttpStatus.FORBIDDEN, "\u6ca1\u6709\u6743\u9650\u64cd\u4f5c\u8be5\u8ba2\u5355");
        }
    }

    private void ensurePendingCancelRequest(TradeOrder order) {
        if (!StatusValues.ORDER_PAID.equals(order.getOrderStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "\u5f53\u524d\u8ba2\u5355\u72b6\u6001\u4e0d\u652f\u6301\u5904\u7406\u53d6\u6d88\u7533\u8bf7");
        }
        if (!hasPendingCancelRequest(order)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "\u5f53\u524d\u6ca1\u6709\u5f85\u5904\u7406\u7684\u53d6\u6d88\u7533\u8bf7");
        }
    }

    private boolean hasPendingCancelRequest(TradeOrder order) {
        return resolveOrderActionState(order).hasPendingCancelRequest();
    }

    private OrderActionState resolveOrderActionState(TradeOrder order) {
        List<OrderDtos.OrderStatusLogView> logs = orderStatusLogService.listLogsByOrderIds(List.of(order.getOrderId()))
            .getOrDefault(order.getOrderId(), List.of());
        return resolveOrderActionState(logs);
    }

    private void ensureAuthenticated(UserInfo currentUser) {
        if (currentUser == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "请先登录");
        }
    }

    private List<OrderDtos.OrderView> toViews(List<TradeOrder> orders, UserInfo currentUser) {
        Map<Long, List<OrderDtos.OrderStatusLogView>> logsByOrderId = orderStatusLogService.listLogsByOrderIds(
            orders.stream().map(TradeOrder::getOrderId).toList()
        );
        return orders.stream()
            .map(order -> toView(order, currentUser, logsByOrderId.getOrDefault(order.getOrderId(), List.of())))
            .toList();
    }

    private OrderDtos.OrderView toView(TradeOrder order,
                                       UserInfo currentUser,
                                       List<OrderDtos.OrderStatusLogView> logs) {
        List<OrderDtos.OrderItemView> items = order.getItems()
            .stream()
            .sorted(Comparator.comparing(OrderItem::getItemId))
            .map(item -> new OrderDtos.OrderItemView(
                item.getItemId(),
                item.getProduct().getProductId(),
                item.getProduct().getProductName(),
                item.getProduct().getStatus(),
                item.getPrice(),
                item.getQuantity(),
                item.getProduct().getSeller().getUserId(),
                item.getProduct().getSeller().getUsername()
            ))
            .toList();
        OrderActionState actionState = resolveOrderActionState(logs);
        boolean isBuyer = currentUser != null && order.getBuyer().getUserId().equals(currentUser.getUserId());
        boolean isSeller = currentUser != null && order.getItems().stream()
            .map(OrderItem::getProduct)
            .anyMatch(product -> product.getSeller().getUserId().equals(currentUser.getUserId()));

        return new OrderDtos.OrderView(
            order.getOrderId(),
            order.getOrderStatus(),
            order.getOrderTime(),
            order.getExpireTime(),
            order.getTotalPrice(),
            order.getOrderRemark(),
            order.getBuyer().getUserId(),
            order.getBuyer().getUsername(),
            items,
            logs,
            isBuyer && StatusValues.ORDER_PENDING.equals(order.getOrderStatus()),
            isBuyer && StatusValues.ORDER_PENDING.equals(order.getOrderStatus()),
            isBuyer && StatusValues.ORDER_PAID.equals(order.getOrderStatus()) && !actionState.hasPendingCancelRequest(),
            isBuyer
                && StatusValues.ORDER_PAID.equals(order.getOrderStatus())
                && actionState.sellerMarkedDelivered()
                && !actionState.hasPendingCancelRequest(),
            actionState.sellerMarkedDelivered(),
            isSeller && StatusValues.ORDER_PAID.equals(order.getOrderStatus()) && !actionState.sellerMarkedDelivered() && !actionState.hasPendingCancelRequest(),
            isSeller && StatusValues.ORDER_PAID.equals(order.getOrderStatus()) && actionState.hasPendingCancelRequest(),
            isSeller && StatusValues.ORDER_PAID.equals(order.getOrderStatus()) && actionState.hasPendingCancelRequest(),
            actionState.hasPendingCancelRequest()
        );
    }

    private OrderActionState resolveOrderActionState(List<OrderDtos.OrderStatusLogView> logs) {
        boolean pendingCancelRequest = false;
        boolean sellerMarkedDelivered = false;
        for (OrderDtos.OrderStatusLogView log : logs) {
            if ("REQUEST_CANCEL".equals(log.actionType())) {
                pendingCancelRequest = true;
            }
            if ("APPROVE_CANCEL".equals(log.actionType()) || "REJECT_CANCEL".equals(log.actionType())) {
                pendingCancelRequest = false;
            }
            if ("SELLER_DELIVERED".equals(log.actionType())) {
                sellerMarkedDelivered = true;
            }
        }
        return new OrderActionState(pendingCancelRequest, sellerMarkedDelivered);
    }

    private TradeOrder createOrderInternal(UserInfo buyer,
                                           Product product,
                                           int quantity,
                                           BigDecimal unitPrice,
                                           String remark,
                                           UserInfo operator,
                                           String statusNote) {
        productService.reserveQuantity(product, quantity, operator);

        TradeOrder order = TradeOrder.builder()
            .buyer(buyer)
            .totalPrice(unitPrice.multiply(BigDecimal.valueOf(quantity)))
            .orderStatus(StatusValues.ORDER_PENDING)
            .orderRemark(remark)
            .expireTime(calculateExpireTime())
            .build();

        OrderItem item = OrderItem.builder()
            .order(order)
            .product(product)
            .quantity(quantity)
            .price(unitPrice)
            .build();
        order.getItems().add(item);

        TradeOrder saved = tradeOrderRepository.save(order);
        orderStatusLogService.record(saved, operator, "CREATE", null, saved.getOrderStatus(), statusNote);
        return saved;
    }

    private void validateOrderCreation(Product product, UserInfo buyer, int quantity) {
        if (quantity < 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "购买数量至少为 1");
        }
        if (!StatusValues.PRODUCT_ON_SALE.equals(product.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "当前商品不可购买");
        }
        if (product.getSeller().getUserId().equals(buyer.getUserId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "不能购买自己发布的商品");
        }
        if (!productService.isSaleListing(product)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "求购商品暂不支持直接下单，请先联系发布者");
        }
    }

    private BigDecimal normalizeUnitPrice(BigDecimal unitPrice) {
        if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "议价价格必须大于 0");
        }
        return unitPrice.setScale(2, RoundingMode.HALF_UP);
    }

    private TradeOrder cancelOrderInternal(TradeOrder order,
                                           UserInfo operator,
                                           String actionType,
                                           String noteText) {
        if (StatusValues.ORDER_CANCELLED.equals(order.getOrderStatus())) {
            return order;
        }
        if (StatusValues.ORDER_FINISHED.equals(order.getOrderStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "已完成订单不能取消");
        }

        order.getItems().forEach(item -> {
            Product product = productService.requireProductForUpdate(item.getProduct().getProductId());
            productService.releaseReservedQuantity(product, item.getQuantity(), operator);
        });

        String previousStatus = order.getOrderStatus();
        order.setOrderStatus(StatusValues.ORDER_CANCELLED);
        order.setExpireTime(null);
        TradeOrder saved = tradeOrderRepository.save(order);
        orderStatusLogService.record(saved, operator, actionType, previousStatus, saved.getOrderStatus(), noteText);
        notifyOrderCancelled(saved, operator, "AUTO_CANCEL".equals(actionType));
        return saved;
    }

    private boolean matchesOrderKeyword(OrderDtos.OrderView order, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return true;
        }
        if (String.valueOf(order.orderId()).contains(keyword)) {
            return true;
        }
        if (contains(order.buyerName(), keyword) || contains(order.remark(), keyword)) {
            return true;
        }
        return order.items().stream().anyMatch(item ->
            contains(item.productName(), keyword) || contains(item.sellerName(), keyword)
        );
    }

    private boolean matchesOrderTime(OrderDtos.OrderView order, LocalDateTime startTime, LocalDateTime endTime) {
        if (startTime == null && endTime == null) {
            return true;
        }
        return TimeRangeFilterSupport.contains(order.orderTime(), startTime, endTime);
    }

    private Comparator<OrderDtos.OrderView> orderComparator(String sortBy, String sortDir) {
        Comparator<OrderDtos.OrderView> comparator = switch (sortBy == null ? "" : sortBy.trim()) {
            case "orderId" -> Comparator.comparing(OrderDtos.OrderView::orderId);
            case "buyerName" -> Comparator.comparing(OrderDtos.OrderView::buyerName, String.CASE_INSENSITIVE_ORDER);
            case "totalPrice" -> Comparator.comparing(OrderDtos.OrderView::totalPrice);
            case "orderStatus" -> Comparator.comparing(OrderDtos.OrderView::orderStatus, String.CASE_INSENSITIVE_ORDER);
            case "expireTime" -> Comparator.comparing(OrderDtos.OrderView::expireTime, Comparator.nullsLast(Comparator.naturalOrder()));
            default -> Comparator.comparing(OrderDtos.OrderView::orderTime);
        };
        return "asc".equalsIgnoreCase(sortDir) ? comparator : comparator.reversed();
    }

    private boolean contains(String value, String keyword) {
        return value != null && value.toLowerCase().contains(keyword);
    }

    private String normalizeRemark(String remark) {
        return StringUtils.hasText(remark) ? remark.trim() : null;
    }

    private LocalDateTime calculateExpireTime() {
        return LocalDateTime.now().plusMinutes(Math.max(pendingTimeoutMinutes, 0));
    }

    private boolean isExpiredPending(TradeOrder order) {
        return StatusValues.ORDER_PENDING.equals(order.getOrderStatus())
            && order.getExpireTime() != null
            && !order.getExpireTime().isAfter(LocalDateTime.now());
    }

    private OrderItem primaryItem(TradeOrder order) {
        return order.getItems().stream()
            .sorted(Comparator.comparing(OrderItem::getItemId))
            .findFirst()
            .orElse(null);
    }

    private void notifySellerOrderCreated(TradeOrder order, OrderItem item) {
        if (item == null) {
            return;
        }
        String remarkSuffix = StringUtils.hasText(order.getOrderRemark()) ? "，备注：" + order.getOrderRemark() : "";
        userNotificationService.notifyUser(
            item.getProduct().getSeller(),
            "新订单待支付",
            order.getBuyer().getUsername() + " 下单了你的商品《" + item.getProduct().getProductName() + "》 x" + item.getQuantity() + remarkSuffix,
            StatusValues.USER_NOTIFICATION_ORDER,
            order.getOrderId(),
            salesOrderPath(order.getOrderId())
        );
    }

    private void notifyBuyerNegotiatedOrderCreated(TradeOrder order, OrderItem item) {
        if (item == null) {
            return;
        }
        String remarkSuffix = StringUtils.hasText(order.getOrderRemark()) ? "，备注：" + order.getOrderRemark() : "";
        userNotificationService.notifyUser(
            order.getBuyer(),
            "议价已确认，待支付订单已生成",
            "商品《" + item.getProduct().getProductName() + "》的议价已确认，订单 #" + order.getOrderId() + " 待支付" + remarkSuffix,
            StatusValues.USER_NOTIFICATION_ORDER,
            order.getOrderId(),
            buyerOrderPath(order.getOrderId())
        );
    }

    private void notifySellerOrderPaid(TradeOrder order) {
        OrderItem item = primaryItem(order);
        if (item == null) {
            return;
        }
        userNotificationService.notifyUser(
            item.getProduct().getSeller(),
            "订单已支付",
            order.getBuyer().getUsername() + " 已支付订单 #" + order.getOrderId() + "，商品《" + item.getProduct().getProductName() + "》可准备交付",
            StatusValues.USER_NOTIFICATION_ORDER,
            order.getOrderId(),
            salesOrderPath(order.getOrderId())
        );
    }

    private void notifySellerCancelRequested(TradeOrder order, UserInfo operator) {
        OrderItem item = primaryItem(order);
        if (item == null || operator == null) {
            return;
        }
        userNotificationService.notifyUser(
            item.getProduct().getSeller(),
            "\u6536\u5230\u53d6\u6d88\u7533\u8bf7",
            operator.getUsername() + " \u5df2\u5bf9\u8ba2\u5355 #" + order.getOrderId() + " \u53d1\u8d77\u53d6\u6d88\u7533\u8bf7\uff0c\u8bf7\u786e\u8ba4\u662f\u5426\u8fdb\u5165\u9000\u6b3e\u6d41\u7a0b",
            StatusValues.USER_NOTIFICATION_ORDER,
            order.getOrderId(),
            salesOrderPath(order.getOrderId())
        );
    }

    private void notifyBuyerCancelRejected(TradeOrder order, UserInfo operator) {
        if (operator == null) {
            return;
        }
        userNotificationService.notifyUser(
            order.getBuyer(),
            "\u53d6\u6d88\u7533\u8bf7\u672a\u901a\u8fc7",
            operator.getUsername() + " \u5df2\u5904\u7406\u8ba2\u5355 #" + order.getOrderId() + " \u7684\u53d6\u6d88\u7533\u8bf7\uff0c\u5f53\u524d\u8ba2\u5355\u4ecd\u53ef\u7ee7\u7eed\u5c65\u7ea6",
            StatusValues.USER_NOTIFICATION_ORDER,
            order.getOrderId(),
            buyerOrderPath(order.getOrderId())
        );
    }

    private void notifyBuyerReadyToComplete(TradeOrder order, UserInfo operator) {
        if (operator == null) {
            return;
        }
        userNotificationService.notifyUser(
            order.getBuyer(),
            "\u5356\u5bb6\u5df2\u786e\u8ba4\u4ea4\u4ed8",
            operator.getUsername() + " \u5df2\u786e\u8ba4\u8ba2\u5355 #" + order.getOrderId() + " \u53ef\u4ea4\u4ed8\uff0c\u8bf7\u9a8c\u6536\u540e\u70b9\u51fb\u201c\u786e\u8ba4\u5b8c\u6210\u201d",
            StatusValues.USER_NOTIFICATION_ORDER,
            order.getOrderId(),
            buyerOrderPath(order.getOrderId())
        );
    }

    private void notifyOrderCancelled(TradeOrder order, UserInfo operator, boolean autoCancelled) {
        OrderItem item = primaryItem(order);
        if (item == null) {
            return;
        }

        UserInfo seller = item.getProduct().getSeller();
        boolean operatorIsBuyer = operator != null && order.getBuyer().getUserId().equals(operator.getUserId());
        boolean operatorIsSeller = operator != null && seller.getUserId().equals(operator.getUserId());

        if (autoCancelled || (operator != null && StatusValues.ROLE_ADMIN.equals(operator.getRole()))) {
            userNotificationService.notifyUser(
                order.getBuyer(),
                autoCancelled ? "订单超时已取消" : "订单已取消",
                autoCancelled
                    ? "订单 #" + order.getOrderId() + " 超时未支付，系统已自动取消并释放库存"
                    : "订单 #" + order.getOrderId() + " 已被管理员取消",
                StatusValues.USER_NOTIFICATION_ORDER,
                order.getOrderId(),
                buyerOrderPath(order.getOrderId())
            );
        }

        if (!operatorIsSeller) {
            userNotificationService.notifyUser(
                seller,
                autoCancelled ? "订单超时取消" : "订单已取消",
                "订单 #" + order.getOrderId() + " 已取消，商品《" + item.getProduct().getProductName() + "》的锁定库存已释放",
                StatusValues.USER_NOTIFICATION_ORDER,
                order.getOrderId(),
                salesOrderPath(order.getOrderId())
            );
        }

        if (!autoCancelled && !operatorIsBuyer && operator != null && !StatusValues.ROLE_ADMIN.equals(operator.getRole())) {
            userNotificationService.notifyUser(
                order.getBuyer(),
                "订单已取消",
                "订单 #" + order.getOrderId() + " 已取消",
                StatusValues.USER_NOTIFICATION_ORDER,
                order.getOrderId(),
                buyerOrderPath(order.getOrderId())
            );
        }
    }

    private void notifySellerOrderCompleted(TradeOrder order) {
        OrderItem item = primaryItem(order);
        if (item == null) {
            return;
        }
        userNotificationService.notifyUser(
            item.getProduct().getSeller(),
            "订单已完成",
            "订单 #" + order.getOrderId() + " 已确认完成，商品《" + item.getProduct().getProductName() + "》成交 " + item.getQuantity() + " 件",
            StatusValues.USER_NOTIFICATION_ORDER,
            order.getOrderId(),
            salesOrderPath(order.getOrderId())
        );
    }

    private String buyerOrderPath(Long orderId) {
        return orderPath("buyer", orderId);
    }

    private String salesOrderPath(Long orderId) {
        return orderPath("sales", orderId);
    }

    private String orderPath(String tab, Long orderId) {
        StringBuilder path = new StringBuilder("/orders");
        if (StringUtils.hasText(tab) || orderId != null) {
            path.append('?');
        }
        if (StringUtils.hasText(tab)) {
            path.append("tab=").append(tab.trim());
        }
        if (orderId != null) {
            if (StringUtils.hasText(tab)) {
                path.append('&');
            }
            path.append("orderId=").append(orderId);
        }
        return path.toString();
    }

    private record OrderActionState(boolean hasPendingCancelRequest, boolean sellerMarkedDelivered) {
    }
}
