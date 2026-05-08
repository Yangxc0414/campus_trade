package com.campus.trade.service;

import com.campus.trade.dto.OrderDtos;
import com.campus.trade.model.OrderStatusLog;
import com.campus.trade.model.TradeOrder;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.OrderStatusLogRepository;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderStatusLogService {

    private final OrderStatusLogRepository orderStatusLogRepository;

    @Transactional
    public void record(TradeOrder order,
                       UserInfo operator,
                       String actionType,
                       String previousStatus,
                       String newStatus,
                       String noteText) {
        orderStatusLogRepository.save(OrderStatusLog.builder()
            .order(order)
            .operator(operator)
            .actionType(actionType)
            .previousStatus(previousStatus)
            .newStatus(newStatus)
            .noteText(noteText)
            .build());
    }

    public Map<Long, List<OrderDtos.OrderStatusLogView>> listLogsByOrderIds(List<Long> orderIds) {
        if (orderIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, List<OrderDtos.OrderStatusLogView>> grouped = new LinkedHashMap<>();
        orderStatusLogRepository.findByOrderOrderIdInOrderByCreateTimeAscLogIdAsc(orderIds)
            .forEach(log -> grouped.computeIfAbsent(log.getOrder().getOrderId(), key -> new ArrayList<>()).add(toView(log)));
        return grouped;
    }

    private OrderDtos.OrderStatusLogView toView(OrderStatusLog log) {
        return new OrderDtos.OrderStatusLogView(
            log.getLogId(),
            log.getActionType(),
            log.getPreviousStatus(),
            log.getNewStatus(),
            log.getNoteText(),
            log.getCreateTime(),
            log.getOperator() == null ? null : log.getOperator().getUserId(),
            log.getOperator() == null ? "系统" : log.getOperator().getUsername()
        );
    }
}
