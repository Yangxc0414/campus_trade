package com.campus.trade.controller;

import com.campus.trade.dto.OrderDtos;
import com.campus.trade.model.UserInfo;
import com.campus.trade.service.OrderService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    public OrderDtos.OrderView create(@AuthenticationPrincipal UserInfo currentUser,
                                      @Valid @RequestBody OrderDtos.CreateOrderRequest request) {
        return orderService.createOrder(currentUser, request);
    }

    @GetMapping("/my")
    public List<OrderDtos.OrderView> myOrders(@AuthenticationPrincipal UserInfo currentUser) {
        return orderService.buyerOrders(currentUser);
    }

    @GetMapping("/sales")
    public List<OrderDtos.OrderView> sales(@AuthenticationPrincipal UserInfo currentUser) {
        return orderService.sellerOrders(currentUser);
    }

    @PutMapping("/{orderId}/pay")
    public OrderDtos.OrderView pay(@PathVariable Long orderId,
                                   @AuthenticationPrincipal UserInfo currentUser) {
        return orderService.payOrder(orderId, currentUser);
    }

    @PutMapping("/{orderId}/cancel")
    public OrderDtos.OrderView cancel(@PathVariable Long orderId,
                                      @AuthenticationPrincipal UserInfo currentUser) {
        return orderService.cancelOrder(orderId, currentUser);
    }

    @PutMapping("/{orderId}/request-cancel")
    public OrderDtos.OrderView requestCancel(@PathVariable Long orderId,
                                             @AuthenticationPrincipal UserInfo currentUser) {
        return orderService.requestCancel(orderId, currentUser);
    }

    @PutMapping("/{orderId}/approve-cancel")
    public OrderDtos.OrderView approveCancel(@PathVariable Long orderId,
                                             @AuthenticationPrincipal UserInfo currentUser) {
        return orderService.approveCancelRequest(orderId, currentUser);
    }

    @PutMapping("/{orderId}/reject-cancel")
    public OrderDtos.OrderView rejectCancel(@PathVariable Long orderId,
                                            @AuthenticationPrincipal UserInfo currentUser) {
        return orderService.rejectCancelRequest(orderId, currentUser);
    }

    @PutMapping("/{orderId}/seller-delivered")
    public OrderDtos.OrderView sellerDelivered(@PathVariable Long orderId,
                                               @AuthenticationPrincipal UserInfo currentUser) {
        return orderService.markDelivered(orderId, currentUser);
    }

    @PutMapping("/{orderId}/complete")
    public OrderDtos.OrderView complete(@PathVariable Long orderId,
                                        @AuthenticationPrincipal UserInfo currentUser) {
        return orderService.completeOrder(orderId, currentUser);
    }
}
