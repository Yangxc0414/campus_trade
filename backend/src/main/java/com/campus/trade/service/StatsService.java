package com.campus.trade.service;

import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AdminDtos;
import com.campus.trade.repository.OrderItemRepository;
import com.campus.trade.repository.ProductRepository;
import com.campus.trade.repository.ReportRepository;
import com.campus.trade.repository.TradeOrderRepository;
import com.campus.trade.repository.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@org.springframework.transaction.annotation.Transactional(readOnly = true)
public class StatsService {

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final TradeOrderRepository tradeOrderRepository;
    private final ReportRepository reportRepository;
    private final OrderItemRepository orderItemRepository;
    private final OracleAnalyticsService oracleAnalyticsService;

    public AdminDtos.DashboardView dashboard() {
        BigDecimal totalTrade = tradeOrderRepository.totalTradeAmount();
        return new AdminDtos.DashboardView(
            userRepository.count(),
            productRepository.count(),
            productRepository.countByStatus(StatusValues.PRODUCT_PENDING),
            tradeOrderRepository.count(),
            reportRepository.countByStatus(StatusValues.REPORT_PENDING),
            totalTrade == null ? BigDecimal.ZERO : totalTrade
        );
    }

    public List<AdminDtos.RankingItem> hotProducts() {
        return oracleAnalyticsService.hotProductsFromView()
            .stream()
            .filter(item -> item.count() != null && item.count() > 0)
            .toList();
    }

    public List<AdminDtos.RankingItem> userTradeRanking() {
        return oracleAnalyticsService.userTradeRankingFromSnapshot()
            .stream()
            .filter(item -> item.amount() != null && item.amount().signum() > 0)
            .toList();
    }

    public List<AdminDtos.RankingItem> categorySales() {
        return orderItemRepository.categorySales()
            .stream()
            .map(row -> new AdminDtos.RankingItem(
                ((Number) row[0]).longValue(),
                (String) row[1],
                null,
                ((Number) row[2]).longValue()
            ))
            .toList();
    }
}
