package com.campus.trade.service;

import com.campus.trade.dto.ProductDtos;
import com.campus.trade.model.Product;
import com.campus.trade.model.ProductAuditLog;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.ProductAuditLogRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductAuditLogService {

    private final ProductAuditLogRepository productAuditLogRepository;

    @Transactional
    public void record(Product product,
                       UserInfo operator,
                       String actionType,
                       String previousStatus,
                       String newStatus,
                       String commentText) {
        productAuditLogRepository.save(ProductAuditLog.builder()
            .product(product)
            .operator(operator)
            .actionType(actionType)
            .previousStatus(previousStatus)
            .newStatus(newStatus)
            .commentText(commentText)
            .build());
    }

    public List<ProductDtos.ProductAuditLogView> listLogs(Long productId) {
        return productAuditLogRepository.findByProductProductIdOrderByCreateTimeAscLogIdAsc(productId)
            .stream()
            .map(this::toView)
            .toList();
    }

    private ProductDtos.ProductAuditLogView toView(ProductAuditLog log) {
        return new ProductDtos.ProductAuditLogView(
            log.getLogId(),
            log.getActionType(),
            log.getPreviousStatus(),
            log.getNewStatus(),
            log.getCommentText(),
            log.getCreateTime(),
            log.getOperator() == null ? null : log.getOperator().getUserId(),
            log.getOperator() == null ? "系统" : log.getOperator().getUsername()
        );
    }
}
