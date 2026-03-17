package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.OrderDtos;
import com.campus.trade.model.OrderItem;
import com.campus.trade.model.Product;
import com.campus.trade.model.TradeOrder;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.TradeOrderRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderService {

    private final TradeOrderRepository tradeOrderRepository;
    private final ProductService productService;
    private final OrderStatusLogService orderStatusLogService;

    @Transactional
    public OrderDtos.OrderView createOrder(UserInfo currentUser, OrderDtos.CreateOrderRequest request) {
        if (request.getQuantity() != null && request.getQuantity() > 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "校园二手商品仅支持单件交易");
        }

        Product product = productService.requireProductForUpdate(request.getProductId());
        if (!StatusValues.PRODUCT_ON_SALE.equals(product.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "当前商品不可购买");
        }
        if (product.getSeller().getUserId().equals(currentUser.getUserId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "不能购买自己发布的商品");
        }

        TradeOrder order = TradeOrder.builder()
            .buyer(currentUser)
            .totalPrice(product.getPrice())
            .orderStatus(StatusValues.ORDER_PENDING)
            .build();

        OrderItem item = OrderItem.builder()
            .order(order)
            .product(product)
            .quantity(1)
            .price(product.getPrice())
            .build();
        order.getItems().add(item);

        TradeOrder saved = tradeOrderRepository.save(order);
        orderStatusLogService.record(saved, currentUser, "CREATE", null, saved.getOrderStatus(), "买家创建订单");
        productService.setProductStatus(product, StatusValues.PRODUCT_SOLD, "商品已被下单", "ORDER_CREATED", currentUser);
        return toViews(List.of(saved)).get(0);
    }

    public List<OrderDtos.OrderView> buyerOrders(UserInfo currentUser) {
        return toViews(tradeOrderRepository.findBuyerOrders(currentUser.getUserId()));
    }

    public List<OrderDtos.OrderView> sellerOrders(UserInfo currentUser) {
        return toViews(tradeOrderRepository.findSellerOrders(currentUser.getUserId()));
    }

    public List<OrderDtos.OrderView> allOrders() {
        return allOrders(null, null, null, null);
    }

    public List<OrderDtos.OrderView> allOrders(String keyword, String status, String sortBy, String sortDir) {
        String normalizedKeyword = keyword == null ? null : keyword.trim().toLowerCase();
        String normalizedStatus = status == null ? null : status.trim();
        return toViews(tradeOrderRepository.findAllDetailed()).stream()
            .filter(order -> normalizedStatus == null || normalizedStatus.isBlank() || normalizedStatus.equals(order.orderStatus()))
            .filter(order -> matchesOrderKeyword(order, normalizedKeyword))
            .sorted(orderComparator(sortBy, sortDir))
            .toList();
    }

    @Transactional
    public OrderDtos.OrderView payOrder(Long orderId, UserInfo currentUser) {
        TradeOrder order = requireOrder(orderId);
        ensureBuyerOrAdmin(order, currentUser);
        if (!StatusValues.ORDER_PENDING.equals(order.getOrderStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "当前订单状态不可支付");
        }
        String previousStatus = order.getOrderStatus();
        order.setOrderStatus(StatusValues.ORDER_PAID);
        TradeOrder saved = tradeOrderRepository.save(order);
        orderStatusLogService.record(saved, currentUser, "PAY", previousStatus, saved.getOrderStatus(), "订单支付成功");
        return toViews(List.of(saved)).get(0);
    }

    @Transactional
    public OrderDtos.OrderView cancelOrder(Long orderId, UserInfo currentUser) {
        TradeOrder order = requireOrder(orderId);
        ensureBuyerOrAdmin(order, currentUser);
        if (StatusValues.ORDER_FINISHED.equals(order.getOrderStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "已完成订单不能取消");
        }
        if (StatusValues.ORDER_CANCELLED.equals(order.getOrderStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "订单已取消");
        }
        String previousStatus = order.getOrderStatus();
        order.setOrderStatus(StatusValues.ORDER_CANCELLED);
        order.getItems().forEach(item -> {
            if (StatusValues.PRODUCT_SOLD.equals(item.getProduct().getStatus())) {
                productService.setProductStatus(item.getProduct(), StatusValues.PRODUCT_ON_SALE, "订单已取消，商品重新上架", "ORDER_CANCELLED", currentUser);
            }
        });
        TradeOrder saved = tradeOrderRepository.save(order);
        orderStatusLogService.record(saved, currentUser, "CANCEL", previousStatus, saved.getOrderStatus(), "订单已取消");
        return toViews(List.of(saved)).get(0);
    }

    @Transactional
    public OrderDtos.OrderView completeOrder(Long orderId, UserInfo currentUser) {
        TradeOrder order = requireOrder(orderId);
        ensureBuyerOrAdmin(order, currentUser);
        if (!StatusValues.ORDER_PAID.equals(order.getOrderStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "仅已支付订单可确认完成");
        }
        String previousStatus = order.getOrderStatus();
        order.setOrderStatus(StatusValues.ORDER_FINISHED);
        TradeOrder saved = tradeOrderRepository.save(order);
        orderStatusLogService.record(saved, currentUser, "COMPLETE", previousStatus, saved.getOrderStatus(), "订单已完成");
        return toViews(List.of(saved)).get(0);
    }

    public TradeOrder requireOrder(Long orderId) {
        return tradeOrderRepository.findDetailedById(orderId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "订单不存在"));
    }

    private void ensureBuyerOrAdmin(TradeOrder order, UserInfo currentUser) {
        boolean permitted = order.getBuyer().getUserId().equals(currentUser.getUserId())
            || StatusValues.ROLE_ADMIN.equals(currentUser.getRole());
        if (!permitted) {
            throw new ApiException(HttpStatus.FORBIDDEN, "没有权限操作该订单");
        }
    }

    private List<OrderDtos.OrderView> toViews(List<TradeOrder> orders) {
        Map<Long, List<OrderDtos.OrderStatusLogView>> logsByOrderId = orderStatusLogService.listLogsByOrderIds(
            orders.stream().map(TradeOrder::getOrderId).toList()
        );
        return orders.stream()
            .map(order -> toView(order, logsByOrderId.getOrDefault(order.getOrderId(), List.of())))
            .toList();
    }

    private OrderDtos.OrderView toView(TradeOrder order, List<OrderDtos.OrderStatusLogView> logs) {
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

        return new OrderDtos.OrderView(
            order.getOrderId(),
            order.getOrderStatus(),
            order.getOrderTime(),
            order.getTotalPrice(),
            order.getBuyer().getUserId(),
            order.getBuyer().getUsername(),
            items,
            logs
        );
    }

    private boolean matchesOrderKeyword(OrderDtos.OrderView order, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return true;
        }
        if (String.valueOf(order.orderId()).contains(keyword)) {
            return true;
        }
        if (contains(order.buyerName(), keyword)) {
            return true;
        }
        return order.items().stream().anyMatch(item ->
            contains(item.productName(), keyword) || contains(item.sellerName(), keyword)
        );
    }

    private Comparator<OrderDtos.OrderView> orderComparator(String sortBy, String sortDir) {
        Comparator<OrderDtos.OrderView> comparator = switch (sortBy == null ? "" : sortBy.trim()) {
            case "orderId" -> Comparator.comparing(OrderDtos.OrderView::orderId);
            case "buyerName" -> Comparator.comparing(OrderDtos.OrderView::buyerName, String.CASE_INSENSITIVE_ORDER);
            case "totalPrice" -> Comparator.comparing(OrderDtos.OrderView::totalPrice);
            case "orderStatus" -> Comparator.comparing(OrderDtos.OrderView::orderStatus, String.CASE_INSENSITIVE_ORDER);
            default -> Comparator.comparing(OrderDtos.OrderView::orderTime);
        };
        return "asc".equalsIgnoreCase(sortDir) ? comparator : comparator.reversed();
    }

    private boolean contains(String value, String keyword) {
        return value != null && value.toLowerCase().contains(keyword);
    }
}
