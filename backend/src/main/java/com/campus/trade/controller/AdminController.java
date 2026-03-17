package com.campus.trade.controller;

import com.campus.trade.dto.AdminDtos;
import com.campus.trade.dto.NoticeDtos;
import com.campus.trade.dto.OrderDtos;
import com.campus.trade.dto.ProductDtos;
import com.campus.trade.dto.ReportDtos;
import com.campus.trade.dto.UserDtos;
import com.campus.trade.model.UserInfo;
import com.campus.trade.service.AdminDataService;
import com.campus.trade.service.NoticeService;
import com.campus.trade.service.OrderService;
import com.campus.trade.service.ProductService;
import com.campus.trade.service.ReportService;
import com.campus.trade.service.StatsService;
import com.campus.trade.service.UserService;
import jakarta.validation.Valid;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private final UserService userService;
    private final ProductService productService;
    private final OrderService orderService;
    private final ReportService reportService;
    private final StatsService statsService;
    private final NoticeService noticeService;
    private final AdminDataService adminDataService;

    @GetMapping("/dashboard")
    public AdminDtos.DashboardView dashboard() {
        return statsService.dashboard();
    }

    @GetMapping("/users")
    public List<UserDtos.UserProfile> users(@RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) String role,
                                            @RequestParam(required = false) String sortBy,
                                            @RequestParam(required = false) String sortDir) {
        return userService.listUsers(keyword, role, sortBy, sortDir);
    }

    @GetMapping("/users/{userId}/trade-summary")
    public UserDtos.TradeSummary userTradeSummary(@PathVariable Long userId) {
        return userService.tradeSummary(userId);
    }

    @PutMapping("/users/{userId}/role")
    public UserDtos.UserProfile updateRole(@PathVariable Long userId,
                                           @Valid @RequestBody AdminDtos.RoleUpdateRequest request,
                                           @AuthenticationPrincipal UserInfo currentUser) {
        return userService.updateRole(userId, request, currentUser);
    }

    @GetMapping("/products")
    public List<ProductDtos.ProductCard> products(@RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) Long categoryId,
                                                  @RequestParam(required = false) String status,
                                                  @RequestParam(required = false) String sortBy,
                                                  @RequestParam(required = false) String sortDir) {
        return productService.adminProducts(keyword, categoryId, status, sortBy, sortDir);
    }

    @PutMapping("/products/{productId}/status")
    public ProductDtos.ProductDetail updateProductStatus(@PathVariable Long productId,
                                                         @Valid @RequestBody AdminDtos.ProductStatusUpdateRequest request,
                                                         @AuthenticationPrincipal UserInfo currentUser) {
        return productService.adminUpdateStatus(productId, request, currentUser);
    }

    @GetMapping("/orders")
    public List<OrderDtos.OrderView> orders(@RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) String status,
                                            @RequestParam(required = false) String sortBy,
                                            @RequestParam(required = false) String sortDir) {
        return orderService.allOrders(keyword, status, sortBy, sortDir);
    }

    @GetMapping("/reports")
    public List<ReportDtos.ReportView> reports(@RequestParam(required = false) String keyword,
                                               @RequestParam(required = false) String status,
                                               @RequestParam(required = false) String sortBy,
                                               @RequestParam(required = false) String sortDir) {
        return reportService.listReports(keyword, status, sortBy, sortDir);
    }

    @PutMapping("/reports/{reportId}/process")
    public ReportDtos.ReportView processReport(@PathVariable Long reportId,
                                               @Valid @RequestBody ReportDtos.ReportProcessRequest request,
                                               @AuthenticationPrincipal UserInfo currentUser) {
        return reportService.processReport(reportId, request, currentUser);
    }

    @GetMapping("/notices")
    public List<NoticeDtos.NoticeView> notices() {
        return noticeService.allNotices();
    }

    @PostMapping("/notices")
    public NoticeDtos.NoticeView createNotice(@AuthenticationPrincipal UserInfo currentUser,
                                              @Valid @RequestBody NoticeDtos.NoticeForm form) {
        return noticeService.create(currentUser, form);
    }

    @PutMapping("/notices/{noticeId}")
    public NoticeDtos.NoticeView updateNotice(@PathVariable Long noticeId,
                                              @Valid @RequestBody NoticeDtos.NoticeForm form) {
        return noticeService.update(noticeId, form);
    }

    @DeleteMapping("/notices/{noticeId}")
    public void deleteNotice(@PathVariable Long noticeId) {
        noticeService.delete(noticeId);
    }

    @GetMapping("/stats/hot-products")
    public List<AdminDtos.RankingItem> hotProducts() {
        return statsService.hotProducts();
    }

    @GetMapping("/stats/user-trade")
    public List<AdminDtos.RankingItem> userTradeRanking() {
        return statsService.userTradeRanking();
    }

    @GetMapping("/stats/category-sales")
    public List<AdminDtos.RankingItem> categorySales() {
        return statsService.categorySales();
    }

    @GetMapping("/export/users")
    public ResponseEntity<byte[]> exportUsers(@RequestParam(required = false) String keyword,
                                              @RequestParam(required = false) String role,
                                              @RequestParam(required = false) String sortBy,
                                              @RequestParam(required = false) String sortDir) {
        return csvResponse("users", adminDataService.exportUsers(keyword, role, sortBy, sortDir));
    }

    @GetMapping("/export/products")
    public ResponseEntity<byte[]> exportProducts(@RequestParam(required = false) String keyword,
                                                 @RequestParam(required = false) Long categoryId,
                                                 @RequestParam(required = false) String status,
                                                 @RequestParam(required = false) String sortBy,
                                                 @RequestParam(required = false) String sortDir) {
        return csvResponse("products", adminDataService.exportProducts(keyword, categoryId, status, sortBy, sortDir));
    }

    @GetMapping("/export/orders")
    public ResponseEntity<byte[]> exportOrders(@RequestParam(required = false) String keyword,
                                               @RequestParam(required = false) String status,
                                               @RequestParam(required = false) String sortBy,
                                               @RequestParam(required = false) String sortDir) {
        return csvResponse("orders", adminDataService.exportOrders(keyword, status, sortBy, sortDir));
    }

    @GetMapping("/export/reports")
    public ResponseEntity<byte[]> exportReports(@RequestParam(required = false) String keyword,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(required = false) String sortBy,
                                                @RequestParam(required = false) String sortDir) {
        return csvResponse("reports", adminDataService.exportReports(keyword, status, sortBy, sortDir));
    }

    @GetMapping("/export/stats")
    public ResponseEntity<byte[]> exportStats() {
        return csvResponse("stats", adminDataService.exportStats());
    }

    @PostMapping(value = "/import/categories", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AdminDtos.ImportResult importCategories(@RequestPart("file") MultipartFile file) {
        return adminDataService.importCategories(file);
    }

    @PostMapping(value = "/import/products", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AdminDtos.ImportResult importProducts(@RequestPart("file") MultipartFile file,
                                                 @AuthenticationPrincipal UserInfo currentUser) {
        return adminDataService.importProducts(file, currentUser);
    }

    private ResponseEntity<byte[]> csvResponse(String prefix, byte[] content) {
        String fileName = prefix + "_" + FILE_TIME.format(LocalDateTime.now()) + ".csv";
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
            .body(content);
    }
}
