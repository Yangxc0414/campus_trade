package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.ReportDtos;
import com.campus.trade.model.Product;
import com.campus.trade.model.Report;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.ReportRepository;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    private final ReportRepository reportRepository;
    private final ProductService productService;

    @Transactional
    public ReportDtos.ReportView createReport(Long productId, UserInfo currentUser, ReportDtos.ReportCreateRequest request) {
        Product product = productService.requireProduct(productId);
        if (product.getSeller().getUserId().equals(currentUser.getUserId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "不能举报自己发布的商品");
        }
        Report report = Report.builder()
            .reporter(currentUser)
            .product(product)
            .reason(request.getReason().trim())
            .status(StatusValues.REPORT_PENDING)
            .build();
        return toView(reportRepository.save(report));
    }

    public List<ReportDtos.ReportView> listReports() {
        return listReports(null, null, null, null);
    }

    public List<ReportDtos.ReportView> listReports(String keyword, String status, String sortBy, String sortDir) {
        String normalizedKeyword = keyword == null ? null : keyword.trim().toLowerCase();
        String normalizedStatus = status == null ? null : status.trim();
        return reportRepository.findAllDetailed()
            .stream()
            .map(this::toView)
            .filter(report -> normalizedStatus == null || normalizedStatus.isBlank() || normalizedStatus.equals(report.status()))
            .filter(report -> matchesReportKeyword(report, normalizedKeyword))
            .sorted(reportComparator(sortBy, sortDir))
            .toList();
    }

    @Transactional
    public ReportDtos.ReportView processReport(Long reportId, ReportDtos.ReportProcessRequest request, UserInfo currentUser) {
        Report report = reportRepository.findById(reportId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "举报记录不存在"));
        if (!StatusValues.REPORT_PENDING.equals(report.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "该举报已处理，不能重复处理");
        }
        boolean approved = Boolean.TRUE.equals(request.getApproved());
        report.setStatus(approved ? StatusValues.REPORT_RESOLVED : StatusValues.REPORT_REJECTED);
        report.setProcessedNote(StringUtils.hasText(request.getNote())
            ? request.getNote().trim()
            : (approved ? "举报成立" : "举报不成立"));
        report.setProcessedTime(LocalDateTime.now());
        if (approved) {
            productService.setProductStatus(report.getProduct(), StatusValues.PRODUCT_OFFLINE, "举报成立，商品下架", "REPORT_APPROVED", currentUser);
        }
        return toView(reportRepository.save(report));
    }

    private ReportDtos.ReportView toView(Report report) {
        return new ReportDtos.ReportView(
            report.getReportId(),
            report.getReporter().getUserId(),
            report.getReporter().getUsername(),
            report.getProduct().getProductId(),
            report.getProduct().getProductName(),
            report.getProduct().getSeller().getUserId(),
            report.getProduct().getSeller().getUsername(),
            report.getReason(),
            report.getStatus(),
            report.getProcessedNote(),
            report.getReportTime(),
            report.getProcessedTime()
        );
    }

    private boolean matchesReportKeyword(ReportDtos.ReportView report, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return true;
        }
        return contains(report.reporterName(), keyword)
            || contains(report.productName(), keyword)
            || contains(report.sellerName(), keyword)
            || contains(report.reason(), keyword);
    }

    private Comparator<ReportDtos.ReportView> reportComparator(String sortBy, String sortDir) {
        Comparator<ReportDtos.ReportView> comparator = switch (sortBy == null ? "" : sortBy.trim()) {
            case "reporterName" -> Comparator.comparing(ReportDtos.ReportView::reporterName, String.CASE_INSENSITIVE_ORDER);
            case "productName" -> Comparator.comparing(ReportDtos.ReportView::productName, String.CASE_INSENSITIVE_ORDER);
            case "status" -> Comparator.comparing(ReportDtos.ReportView::status, String.CASE_INSENSITIVE_ORDER);
            default -> Comparator.comparing(ReportDtos.ReportView::reportTime);
        };
        return "asc".equalsIgnoreCase(sortDir) ? comparator : comparator.reversed();
    }

    private boolean contains(String value, String keyword) {
        return value != null && value.toLowerCase().contains(keyword);
    }
}
