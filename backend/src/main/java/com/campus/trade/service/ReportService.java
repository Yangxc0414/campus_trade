package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.MeaningfulTextGuard;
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
    private final UserNotificationService userNotificationService;

    @Transactional
    public ReportDtos.ReportView createReport(Long productId, UserInfo currentUser, ReportDtos.ReportCreateRequest request) {
        Product product = productService.requireProduct(productId);
        if (product.getSeller().getUserId().equals(currentUser.getUserId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "不能举报自己发布的商品");
        }
        if (reportRepository.countByReporterAndProductAndStatus(
            currentUser.getUserId(),
            productId,
            StatusValues.REPORT_PENDING
        ) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "你已提交过该商品的待处理举报，请等待管理员处理");
        }
        String normalizedReason = MeaningfulTextGuard.normalizeRequiredText(
            request.getReason(),
            "举报原因不能为空",
            "举报原因疑似编码异常，请重新输入后再提交"
        );
        Report report = Report.builder()
            .reporter(currentUser)
            .product(product)
            .reason(normalizedReason)
            .status(StatusValues.REPORT_PENDING)
            .build();
        return toView(reportRepository.save(report));
    }

    public List<ReportDtos.ReportView> listReports() {
        return listReports(null, null, null, null);
    }

    public List<ReportDtos.ReportView> listReports(String keyword, String status, String sortBy, String sortDir) {
        return listReports(keyword, status, sortBy, sortDir, null, null);
    }

    public List<ReportDtos.ReportView> listReports(String keyword,
                                                   String status,
                                                   String sortBy,
                                                   String sortDir,
                                                   LocalDateTime startTime,
                                                   LocalDateTime endTime) {
        TimeRangeFilterSupport.validate(startTime, endTime);
        String normalizedKeyword = keyword == null ? null : keyword.trim().toLowerCase();
        String normalizedStatus = status == null ? null : status.trim();
        return reportRepository.findAllDetailed()
            .stream()
            .map(this::toView)
            .filter(report -> normalizedStatus == null || normalizedStatus.isBlank() || normalizedStatus.equals(report.status()))
            .filter(report -> matchesReportKeyword(report, normalizedKeyword))
            .filter(report -> matchesReportTime(report, startTime, endTime))
            .sorted(reportComparator(sortBy, sortDir))
            .toList();
    }

    public ReportDtos.ReportView adminReportDetail(Long reportId, UserInfo currentUser) {
        ensureAdmin(currentUser);
        return toView(requireDetailedReport(reportId));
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
        Report saved = reportRepository.save(report);
        notifyReportProcessed(saved, approved);
        return toView(saved);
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

    private Report requireDetailedReport(Long reportId) {
        return reportRepository.findByReportId(reportId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "举报记录不存在"));
    }

    private void ensureAdmin(UserInfo currentUser) {
        if (currentUser == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "请先登录");
        }
        if (!StatusValues.ROLE_ADMIN.equals(currentUser.getRole())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "只有管理员可以查看举报处理详情");
        }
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

    private boolean matchesReportTime(ReportDtos.ReportView report, LocalDateTime startTime, LocalDateTime endTime) {
        if (startTime == null && endTime == null) {
            return true;
        }
        return TimeRangeFilterSupport.contains(report.reportTime(), startTime, endTime);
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

    private void notifyReportProcessed(Report report, boolean approved) {
        String targetPath = "/products/" + report.getProduct().getProductId();
        String processedNote = StringUtils.hasText(report.getProcessedNote()) ? report.getProcessedNote() : null;

        userNotificationService.notifyUser(
            report.getReporter(),
            approved ? "举报处理结果：已成立" : "举报处理结果：未成立",
            "你对商品《" + report.getProduct().getProductName() + "》的举报已处理"
                + (processedNote == null ? "" : "，说明：" + processedNote),
            StatusValues.USER_NOTIFICATION_REPORT,
            report.getReportId(),
            targetPath
        );

        userNotificationService.notifyUser(
            report.getProduct().getSeller(),
            approved ? "商品因举报被下架" : "商品举报处理完成",
            "你的商品《" + report.getProduct().getProductName() + "》的举报已处理，结果为"
                + (approved ? "成立并下架" : "不成立")
                + (processedNote == null ? "" : "，说明：" + processedNote),
            StatusValues.USER_NOTIFICATION_REPORT,
            report.getReportId(),
            targetPath
        );
    }
}
