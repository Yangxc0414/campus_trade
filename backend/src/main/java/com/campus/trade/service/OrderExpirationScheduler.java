package com.campus.trade.service;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OrderExpirationScheduler {

    private final OrderService orderService;

    @Scheduled(fixedDelayString = "${app.orders.expiration-check-fixed-delay-ms:60000}")
    public void releaseExpiredPendingOrders() {
        orderService.releaseExpiredPendingOrders();
    }
}
