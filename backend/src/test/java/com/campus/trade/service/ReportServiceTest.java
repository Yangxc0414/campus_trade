package com.campus.trade.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.ReportDtos;
import com.campus.trade.model.Product;
import com.campus.trade.model.Report;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.ReportRepository;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock
    private ReportRepository reportRepository;

    @Mock
    private ProductService productService;

    @Mock
    private UserNotificationService userNotificationService;

    @InjectMocks
    private ReportService reportService;

    @Test
    void createReportRejectsQuestionMarkOnlyReason() {
        UserInfo seller = user(2L, "seller", StatusValues.ROLE_USER);
        UserInfo reporter = user(1L, "reporter", StatusValues.ROLE_USER);
        Product product = Product.builder()
            .productId(18L)
            .productName("Keyboard")
            .seller(seller)
            .status(StatusValues.PRODUCT_ON_SALE)
            .build();
        ReportDtos.ReportCreateRequest request = new ReportDtos.ReportCreateRequest();
        request.setReason("????????,??????????????");

        when(productService.requireProduct(product.getProductId())).thenReturn(product);
        when(reportRepository.countByReporterAndProductAndStatus(reporter.getUserId(), product.getProductId(), StatusValues.REPORT_PENDING))
            .thenReturn(0L);

        assertThatThrownBy(() -> reportService.createReport(product.getProductId(), reporter, request))
            .isInstanceOf(ApiException.class)
            .satisfies(exception -> {
                ApiException apiException = (ApiException) exception;
                assertThat(apiException.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(apiException.getMessage()).contains("编码异常");
            });
    }

    @Test
    void createReportTrimsAndPersistsNormalReason() {
        UserInfo seller = user(2L, "seller", StatusValues.ROLE_USER);
        UserInfo reporter = user(1L, "reporter", StatusValues.ROLE_USER);
        Product product = Product.builder()
            .productId(18L)
            .productName("Keyboard")
            .seller(seller)
            .status(StatusValues.PRODUCT_ON_SALE)
            .build();
        ReportDtos.ReportCreateRequest request = new ReportDtos.ReportCreateRequest();
        request.setReason("  商品描述与实际图片明显不符，请管理员复核。  ");

        when(productService.requireProduct(product.getProductId())).thenReturn(product);
        when(reportRepository.countByReporterAndProductAndStatus(reporter.getUserId(), product.getProductId(), StatusValues.REPORT_PENDING))
            .thenReturn(0L);
        when(reportRepository.save(any(Report.class))).thenAnswer(invocation -> {
            Report report = invocation.getArgument(0);
            report.setReportId(9L);
            report.setReportTime(LocalDateTime.of(2026, 4, 14, 19, 40));
            return report;
        });

        ReportDtos.ReportView view = reportService.createReport(product.getProductId(), reporter, request);

        assertThat(view.reportId()).isEqualTo(9L);
        assertThat(view.reason()).isEqualTo("商品描述与实际图片明显不符，请管理员复核。");
        assertThat(view.productName()).isEqualTo("Keyboard");
        assertThat(view.reporterName()).isEqualTo("reporter");
    }

    private UserInfo user(Long userId, String username, String role) {
        return UserInfo.builder()
            .userId(userId)
            .username(username)
            .role(role)
            .build();
    }
}
