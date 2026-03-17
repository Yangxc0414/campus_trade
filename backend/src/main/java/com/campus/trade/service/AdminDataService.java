package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AdminDtos;
import com.campus.trade.dto.OrderDtos;
import com.campus.trade.dto.ProductDtos;
import com.campus.trade.dto.ReportDtos;
import com.campus.trade.dto.UserDtos;
import com.campus.trade.model.Category;
import com.campus.trade.model.Product;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.CategoryRepository;
import com.campus.trade.repository.ProductRepository;
import com.campus.trade.repository.UserRepository;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminDataService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final UserService userService;
    private final ProductService productService;
    private final OrderService orderService;
    private final ReportService reportService;
    private final StatsService statsService;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final ProductAuditLogService productAuditLogService;

    public byte[] exportUsers(String keyword, String role, String sortBy, String sortDir) {
        List<UserDtos.UserProfile> users = userService.listUsers(keyword, role, sortBy, sortDir);
        return writeCsv(writer -> {
            writer.writeRow("userId", "username", "email", "phone", "role", "registerTime", "rating");
            for (UserDtos.UserProfile user : users) {
                writer.writeRow(
                    user.userId(),
                    user.username(),
                    user.email(),
                    user.phone(),
                    user.role(),
                    formatDateTime(user.registerTime()),
                    user.rating()
                );
            }
        });
    }

    public byte[] exportProducts(String keyword,
                                 Long categoryId,
                                 String status,
                                 String sortBy,
                                 String sortDir) {
        List<ProductDtos.ProductCard> products = productService.adminProducts(keyword, categoryId, status, sortBy, sortDir);
        return writeCsv(writer -> {
            writer.writeRow(
                "productId",
                "productName",
                "description",
                "price",
                "status",
                "categoryId",
                "categoryName",
                "sellerId",
                "sellerName",
                "sellerRating",
                "createTime",
                "auditComment"
            );
            for (ProductDtos.ProductCard product : products) {
                writer.writeRow(
                    product.productId(),
                    product.productName(),
                    product.description(),
                    product.price(),
                    product.status(),
                    product.categoryId(),
                    product.categoryName(),
                    product.sellerId(),
                    product.sellerName(),
                    product.sellerRating(),
                    formatDateTime(product.createTime()),
                    product.auditComment()
                );
            }
        });
    }

    public byte[] exportOrders(String keyword, String status, String sortBy, String sortDir) {
        List<OrderDtos.OrderView> orders = orderService.allOrders(keyword, status, sortBy, sortDir);
        return writeCsv(writer -> {
            writer.writeRow(
                "orderId",
                "orderStatus",
                "orderTime",
                "totalPrice",
                "buyerId",
                "buyerName",
                "itemCount",
                "products",
                "sellers"
            );
            for (OrderDtos.OrderView order : orders) {
                writer.writeRow(
                    order.orderId(),
                    order.orderStatus(),
                    formatDateTime(order.orderTime()),
                    order.totalPrice(),
                    order.buyerId(),
                    order.buyerName(),
                    order.items().size(),
                    order.items().stream().map(OrderDtos.OrderItemView::productName).distinct().reduce((left, right) -> left + " | " + right).orElse(""),
                    order.items().stream().map(OrderDtos.OrderItemView::sellerName).distinct().reduce((left, right) -> left + " | " + right).orElse("")
                );
            }
        });
    }

    public byte[] exportReports(String keyword, String status, String sortBy, String sortDir) {
        List<ReportDtos.ReportView> reports = reportService.listReports(keyword, status, sortBy, sortDir);
        return writeCsv(writer -> {
            writer.writeRow(
                "reportId",
                "status",
                "reportTime",
                "processedTime",
                "reporterName",
                "productName",
                "sellerName",
                "reason",
                "processedNote"
            );
            for (ReportDtos.ReportView report : reports) {
                writer.writeRow(
                    report.reportId(),
                    report.status(),
                    formatDateTime(report.reportTime()),
                    formatDateTime(report.processedTime()),
                    report.reporterName(),
                    report.productName(),
                    report.sellerName(),
                    report.reason(),
                    report.processedNote()
                );
            }
        });
    }

    public byte[] exportStats() {
        AdminDtos.DashboardView dashboard = statsService.dashboard();
        List<AdminDtos.RankingItem> hotProducts = statsService.hotProducts();
        List<AdminDtos.RankingItem> userTrade = statsService.userTradeRanking();
        List<AdminDtos.RankingItem> categorySales = statsService.categorySales();

        return writeCsv(writer -> {
            writer.writeRow("统计概览");
            writer.writeRow("metric", "value");
            writer.writeRow("registeredUsers", dashboard.userCount());
            writer.writeRow("productCount", dashboard.productCount());
            writer.writeRow("pendingProductCount", dashboard.pendingProductCount());
            writer.writeRow("orderCount", dashboard.orderCount());
            writer.writeRow("pendingReportCount", dashboard.pendingReportCount());
            writer.writeRow("totalTradeAmount", dashboard.totalTradeAmount());
            writer.blankLine();

            writer.writeRow("热门商品排行");
            writer.writeRow("productId", "productName", "salesCount");
            for (AdminDtos.RankingItem item : hotProducts) {
                writer.writeRow(item.id(), item.name(), item.count());
            }
            writer.blankLine();

            writer.writeRow("用户交易排行");
            writer.writeRow("userId", "username", "tradeAmount");
            for (AdminDtos.RankingItem item : userTrade) {
                writer.writeRow(item.id(), item.name(), item.amount());
            }
            writer.blankLine();

            writer.writeRow("分类销售统计");
            writer.writeRow("categoryId", "categoryName", "salesCount");
            for (AdminDtos.RankingItem item : categorySales) {
                writer.writeRow(item.id(), item.name(), item.count());
            }
        });
    }

    @Transactional
    public AdminDtos.ImportResult importCategories(MultipartFile file) {
        List<Map<String, String>> rows = parseCsv(file);
        List<String> messages = new ArrayList<>();
        long success = 0;
        long failed = 0;

        for (int index = 0; index < rows.size(); index++) {
            Map<String, String> row = rows.get(index);
            try {
                String categoryName = firstValue(row, "categoryname", "name", "分类名称", "分类");
                if (!StringUtils.hasText(categoryName)) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "分类名称不能为空");
                }
                if (categoryRepository.findByCategoryNameIgnoreCase(categoryName.trim()).isPresent()) {
                    messages.add("第 " + (index + 2) + " 行已跳过：分类已存在");
                    continue;
                }
                categoryRepository.save(Category.builder().categoryName(categoryName.trim()).build());
                success++;
            } catch (Exception ex) {
                failed++;
                messages.add("第 " + (index + 2) + " 行导入失败：" + ex.getMessage());
            }
        }

        return new AdminDtos.ImportResult(rows.size(), success, failed, messages);
    }

    @Transactional
    public AdminDtos.ImportResult importProducts(MultipartFile file, UserInfo currentUser) {
        List<Map<String, String>> rows = parseCsv(file);
        List<String> messages = new ArrayList<>();
        long success = 0;
        long failed = 0;

        for (int index = 0; index < rows.size(); index++) {
            Map<String, String> row = rows.get(index);
            try {
                String productName = firstValue(row, "productname", "name", "商品名称");
                if (!StringUtils.hasText(productName)) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "商品名称不能为空");
                }

                BigDecimal price = new BigDecimal(requiredValue(row, "price", "价格"));
                if (price.compareTo(BigDecimal.ZERO) <= 0) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "商品价格必须大于 0");
                }

                Category category = resolveCategory(row);
                UserInfo seller = resolveSeller(row, currentUser);
                String status = normalizeProductStatus(firstValue(row, "status", "商品状态"));
                String auditComment = StringUtils.hasText(firstValue(row, "auditcomment", "审核说明"))
                    ? firstValue(row, "auditcomment", "审核说明").trim()
                    : "批量导入";

                Product product = Product.builder()
                    .productName(productName.trim())
                    .description(trimToNull(firstValue(row, "description", "商品描述", "描述")))
                    .price(price)
                    .seller(seller)
                    .category(category)
                    .status(status)
                    .auditComment(auditComment)
                    .createTime(parseDateTime(firstValue(row, "createtime", "发布时间", "create_time")))
                    .build();

                Product saved = productRepository.save(product);
                productAuditLogService.record(saved, currentUser, "IMPORT", null, saved.getStatus(), saved.getAuditComment());
                success++;
            } catch (Exception ex) {
                failed++;
                messages.add("第 " + (index + 2) + " 行导入失败：" + ex.getMessage());
            }
        }

        return new AdminDtos.ImportResult(rows.size(), success, failed, messages);
    }

    private Category resolveCategory(Map<String, String> row) {
        String categoryId = firstValue(row, "categoryid", "category_id");
        if (StringUtils.hasText(categoryId)) {
            Long id = Long.parseLong(categoryId.trim());
            return categoryRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "分类 ID 不存在：" + id));
        }

        String categoryName = firstValue(row, "categoryname", "category", "分类名称", "分类");
        if (!StringUtils.hasText(categoryName)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "必须提供分类 ID 或分类名称");
        }
        return categoryRepository.findByCategoryNameIgnoreCase(categoryName.trim())
            .orElseGet(() -> categoryRepository.save(Category.builder().categoryName(categoryName.trim()).build()));
    }

    private UserInfo resolveSeller(Map<String, String> row, UserInfo currentUser) {
        String sellerUsername = firstValue(row, "sellerusername", "seller", "sellername", "卖家账号");
        if (!StringUtils.hasText(sellerUsername)) {
            return currentUser;
        }
        return userRepository.findByUsername(sellerUsername.trim())
            .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "卖家账号不存在：" + sellerUsername));
    }

    private String normalizeProductStatus(String value) {
        if (!StringUtils.hasText(value)) {
            return StatusValues.PRODUCT_PENDING;
        }
        String normalized = value.trim();
        return switch (normalized.toUpperCase()) {
            case "PENDING", "待审核" -> StatusValues.PRODUCT_PENDING;
            case "ON_SALE", "ONSALE", "在售" -> StatusValues.PRODUCT_ON_SALE;
            case "SOLD", "已售" -> StatusValues.PRODUCT_SOLD;
            case "OFFLINE", "下架" -> StatusValues.PRODUCT_OFFLINE;
            case "REJECTED", "已驳回" -> StatusValues.PRODUCT_REJECTED;
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "不支持的商品状态：" + value);
        };
    }

    private LocalDateTime parseDateTime(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim(), DATE_TIME_FORMATTER);
        } catch (DateTimeParseException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "时间格式必须为 yyyy-MM-dd HH:mm:ss");
        }
    }

    private String requiredValue(Map<String, String> row, String... keys) {
        String value = firstValue(row, keys);
        if (!StringUtils.hasText(value)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "缺少必填列：" + keys[0]);
        }
        return value.trim();
    }

    private String firstValue(Map<String, String> row, String... keys) {
        for (String key : keys) {
            String value = row.get(normalizeHeader(key));
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return null;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private List<Map<String, String>> parseCsv(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "导入文件不能为空");
        }

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String headerLine = null;
            while ((headerLine = reader.readLine()) != null) {
                if (StringUtils.hasText(headerLine)) {
                    break;
                }
            }
            if (!StringUtils.hasText(headerLine)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "CSV 文件缺少表头");
            }

            List<String> headers = parseCsvLine(headerLine).stream()
                .map(this::normalizeHeader)
                .toList();
            List<Map<String, String>> rows = new ArrayList<>();
            String line;
            while ((line = reader.readLine()) != null) {
                if (!StringUtils.hasText(line)) {
                    continue;
                }
                List<String> values = parseCsvLine(line);
                Map<String, String> row = new LinkedHashMap<>();
                for (int index = 0; index < headers.size(); index++) {
                    row.put(headers.get(index), index < values.size() ? values.get(index).trim() : "");
                }
                rows.add(row);
            }
            return rows;
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CSV 文件读取失败");
        }
    }

    private List<String> parseCsvLine(String line) {
        List<String> values = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (int index = 0; index < line.length(); index++) {
            char ch = line.charAt(index);
            if (ch == '"') {
                if (inQuotes && index + 1 < line.length() && line.charAt(index + 1) == '"') {
                    current.append('"');
                    index++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (ch == ',' && !inQuotes) {
                values.add(current.toString());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        values.add(current.toString());
        return values;
    }

    private String normalizeHeader(String header) {
        if (header == null) {
            return "";
        }
        return header.replace("\uFEFF", "")
            .replace("_", "")
            .replace("-", "")
            .replace(" ", "")
            .trim()
            .toLowerCase();
    }

    private String formatDateTime(LocalDateTime value) {
        return value == null ? "" : DATE_TIME_FORMATTER.format(value);
    }

    private byte[] writeCsv(CsvConsumer consumer) {
        try {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            outputStream.write(new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});
            try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8))) {
                consumer.accept(new CsvWriter(writer));
                writer.flush();
            }
            return outputStream.toByteArray();
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "CSV 导出失败");
        }
    }

    @FunctionalInterface
    private interface CsvConsumer {
        void accept(CsvWriter writer) throws IOException;
    }

    private static final class CsvWriter {

        private final BufferedWriter writer;

        private CsvWriter(BufferedWriter writer) {
            this.writer = writer;
        }

        private void writeRow(Object... values) throws IOException {
            for (int index = 0; index < values.length; index++) {
                if (index > 0) {
                    writer.write(',');
                }
                writer.write(escape(values[index]));
            }
            writer.newLine();
        }

        private void blankLine() throws IOException {
            writer.newLine();
        }

        private String escape(Object value) {
            if (value == null) {
                return "";
            }
            String text = String.valueOf(value);
            if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
                return "\"" + text.replace("\"", "\"\"") + "\"";
            }
            return text;
        }
    }
}
