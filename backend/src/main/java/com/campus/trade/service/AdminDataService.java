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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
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
        return exportUsers(keyword, role, sortBy, sortDir, null, null);
    }

    public byte[] exportUsers(String keyword,
                              String role,
                              String sortBy,
                              String sortDir,
                              LocalDateTime startTime,
                              LocalDateTime endTime) {
        List<UserDtos.UserProfile> users = userService.listUsers(keyword, role, sortBy, sortDir, startTime, endTime);
        return writeCsv(writer -> {
            writer.writeRow("userId", "username", "email", "phone", "role", "registerTime", "rating", "ratingCount");
            for (UserDtos.UserProfile user : users) {
                writer.writeRow(
                    user.userId(),
                    user.username(),
                    user.email(),
                    user.phone(),
                    user.role(),
                    formatDateTime(user.registerTime()),
                    user.rating(),
                    user.ratingCount()
                );
            }
        });
    }

    public byte[] exportProducts(String keyword,
                                 Long categoryId,
                                 String status,
                                 String sortBy,
                                 String sortDir) {
        return exportProducts(keyword, categoryId, status, sortBy, sortDir, null, null);
    }

    public byte[] exportProducts(String keyword,
                                 Long categoryId,
                                 String status,
                                 String sortBy,
                                 String sortDir,
                                 LocalDateTime startTime,
                                 LocalDateTime endTime) {
        List<ProductDtos.ProductCard> products = productService.adminProducts(keyword, categoryId, status, sortBy, sortDir, startTime, endTime);
        return writeCsv(writer -> {
            writer.writeRow(
                "productId",
                "productName",
                "description",
                "price",
                "listingType",
                "singleItem",
                "totalQuantity",
                "soldQuantity",
                "reservedQuantity",
                "availableQuantity",
                "status",
                "categoryId",
                "categoryName",
                "sellerId",
                "sellerName",
                "sellerRating",
                "sellerRatingCount",
                "createTime",
                "auditComment"
            );
            for (ProductDtos.ProductCard product : products) {
                writer.writeRow(
                    product.productId(),
                    product.productName(),
                    product.description(),
                    product.price(),
                    product.listingType(),
                    product.singleItem(),
                    product.totalQuantity(),
                    product.soldQuantity(),
                    product.reservedQuantity(),
                    product.availableQuantity(),
                    product.status(),
                    product.categoryId(),
                    product.categoryName(),
                    product.sellerId(),
                    product.sellerName(),
                    product.sellerRating(),
                    product.sellerRatingCount(),
                    formatDateTime(product.createTime()),
                    product.auditComment()
                );
            }
        });
    }

    public byte[] exportOrders(String keyword, String status, String sortBy, String sortDir) {
        return exportOrders(keyword, status, sortBy, sortDir, null, null);
    }

    public byte[] exportOrders(String keyword,
                               String status,
                               String sortBy,
                               String sortDir,
                               LocalDateTime startTime,
                               LocalDateTime endTime) {
        List<OrderDtos.OrderView> orders = orderService.allOrders(keyword, status, sortBy, sortDir, startTime, endTime);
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
        return exportReports(keyword, status, sortBy, sortDir, null, null);
    }

    public byte[] exportReports(String keyword,
                                String status,
                                String sortBy,
                                String sortDir,
                                LocalDateTime startTime,
                                LocalDateTime endTime) {
        List<ReportDtos.ReportView> reports = reportService.listReports(keyword, status, sortBy, sortDir, startTime, endTime);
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

    public byte[] exportStats(LocalDateTime startTime, LocalDateTime endTime) {
        TimeRangeFilterSupport.validate(startTime, endTime);
        if (startTime == null && endTime == null) {
            return exportStats();
        }

        List<UserDtos.UserProfile> users = userService.listUsers(null, null, null, null, startTime, endTime);
        List<ProductDtos.ProductCard> filteredProducts = productService.adminProducts(null, null, null, null, null, startTime, endTime);
        List<OrderDtos.OrderView> filteredOrders = orderService.allOrders(null, null, null, null, startTime, endTime);
        List<ReportDtos.ReportView> filteredReports = reportService.listReports(null, null, null, null, startTime, endTime);
        Map<Long, ProductDtos.ProductCard> productIndex = buildProductIndex();

        return writeStatsCsv(
            buildFilteredDashboard(filteredProducts, filteredOrders, filteredReports, users),
            buildHotProducts(filteredOrders),
            buildUserTradeRanking(filteredOrders),
            buildCategorySales(filteredOrders, productIndex),
            startTime,
            endTime
        );
    }

    private byte[] writeStatsCsv(AdminDtos.DashboardView dashboard,
                                 List<AdminDtos.RankingItem> hotProducts,
                                 List<AdminDtos.RankingItem> userTrade,
                                 List<AdminDtos.RankingItem> categorySales,
                                 LocalDateTime startTime,
                                 LocalDateTime endTime) {
        return writeCsv(writer -> {
            writer.writeRow("statistics");
            writer.writeRow("rangeStart", formatDateTime(startTime));
            writer.writeRow("rangeEnd", formatDateTime(endTime));
            writer.writeRow("metric", "value");
            writer.writeRow("registeredUsers", dashboard.userCount());
            writer.writeRow("productCount", dashboard.productCount());
            writer.writeRow("pendingProductCount", dashboard.pendingProductCount());
            writer.writeRow("orderCount", dashboard.orderCount());
            writer.writeRow("pendingReportCount", dashboard.pendingReportCount());
            writer.writeRow("totalTradeAmount", dashboard.totalTradeAmount());
            writer.blankLine();

            writer.writeRow("hotProducts");
            writer.writeRow("productId", "productName", "salesCount");
            for (AdminDtos.RankingItem item : hotProducts) {
                writer.writeRow(item.id(), item.name(), item.count());
            }
            writer.blankLine();

            writer.writeRow("userTradeRanking");
            writer.writeRow("userId", "username", "tradeAmount");
            for (AdminDtos.RankingItem item : userTrade) {
                writer.writeRow(item.id(), item.name(), item.amount());
            }
            writer.blankLine();

            writer.writeRow("categorySales");
            writer.writeRow("categoryId", "categoryName", "salesCount");
            for (AdminDtos.RankingItem item : categorySales) {
                writer.writeRow(item.id(), item.name(), item.count());
            }
        });
    }

    private AdminDtos.DashboardView buildFilteredDashboard(List<ProductDtos.ProductCard> products,
                                                           List<OrderDtos.OrderView> orders,
                                                           List<ReportDtos.ReportView> reports,
                                                           List<UserDtos.UserProfile> users) {
        BigDecimal totalTradeAmount = orders.stream()
            .filter(order -> !StatusValues.ORDER_CANCELLED.equals(order.orderStatus()))
            .map(OrderDtos.OrderView::totalPrice)
            .filter(amount -> amount != null)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        long pendingProductCount = products.stream()
            .filter(product -> StatusValues.PRODUCT_PENDING.equals(product.status()))
            .count();
        long pendingReportCount = reports.stream()
            .filter(report -> StatusValues.REPORT_PENDING.equals(report.status()))
            .count();

        return new AdminDtos.DashboardView(
            users.size(),
            products.size(),
            pendingProductCount,
            orders.size(),
            pendingReportCount,
            totalTradeAmount
        );
    }

    private List<AdminDtos.RankingItem> buildHotProducts(List<OrderDtos.OrderView> orders) {
        Map<Long, ProductCountAccumulator> ranking = new LinkedHashMap<>();
        orders.stream()
            .filter(order -> !StatusValues.ORDER_CANCELLED.equals(order.orderStatus()))
            .flatMap(order -> order.items().stream())
            .forEach(item -> ranking.compute(item.productId(), (productId, current) -> {
                long currentCount = current == null ? 0 : current.count();
                return new ProductCountAccumulator(productId, item.productName(), currentCount + quantity(item.quantity()));
            }));

        return ranking.values().stream()
            .sorted(Comparator
                .comparing(ProductCountAccumulator::count, Comparator.reverseOrder())
                .thenComparing(ProductCountAccumulator::id, Comparator.nullsLast(Comparator.reverseOrder())))
            .map(item -> new AdminDtos.RankingItem(item.id(), item.name(), null, item.count()))
            .toList();
    }

    private List<AdminDtos.RankingItem> buildUserTradeRanking(List<OrderDtos.OrderView> orders) {
        Map<Long, UserTradeAccumulator> ranking = new LinkedHashMap<>();
        orders.stream()
            .filter(order -> !StatusValues.ORDER_CANCELLED.equals(order.orderStatus()))
            .forEach(order -> ranking.compute(order.buyerId(), (buyerId, current) -> {
                BigDecimal currentAmount = current == null ? BigDecimal.ZERO : current.amount();
                BigDecimal orderAmount = order.totalPrice() == null ? BigDecimal.ZERO : order.totalPrice();
                return new UserTradeAccumulator(buyerId, order.buyerName(), currentAmount.add(orderAmount));
            }));

        return ranking.values().stream()
            .sorted(Comparator
                .comparing(UserTradeAccumulator::amount, Comparator.reverseOrder())
                .thenComparing(UserTradeAccumulator::id, Comparator.nullsLast(Comparator.reverseOrder())))
            .map(item -> new AdminDtos.RankingItem(item.id(), item.name(), item.amount(), null))
            .toList();
    }

    private List<AdminDtos.RankingItem> buildCategorySales(List<OrderDtos.OrderView> orders,
                                                           Map<Long, ProductDtos.ProductCard> productIndex) {
        Map<Long, ProductCountAccumulator> ranking = new LinkedHashMap<>();
        orders.stream()
            .filter(order -> !StatusValues.ORDER_CANCELLED.equals(order.orderStatus()))
            .flatMap(order -> order.items().stream())
            .forEach(item -> {
                ProductDtos.ProductCard product = productIndex.get(item.productId());
                if (product == null || product.categoryId() == null) {
                    return;
                }
                ranking.compute(product.categoryId(), (categoryId, current) -> {
                    long currentCount = current == null ? 0 : current.count();
                    return new ProductCountAccumulator(categoryId, product.categoryName(), currentCount + quantity(item.quantity()));
                });
            });

        return ranking.values().stream()
            .sorted(Comparator
                .comparing(ProductCountAccumulator::count, Comparator.reverseOrder())
                .thenComparing(ProductCountAccumulator::id, Comparator.nullsLast(Comparator.reverseOrder())))
            .map(item -> new AdminDtos.RankingItem(item.id(), item.name(), null, item.count()))
            .toList();
    }

    private Map<Long, ProductDtos.ProductCard> buildProductIndex() {
        Map<Long, ProductDtos.ProductCard> products = new LinkedHashMap<>();
        for (ProductDtos.ProductCard product : productService.adminProducts(null, null, null, null, null)) {
            products.put(product.productId(), product);
        }
        return products;
    }

    private long quantity(Integer value) {
        return value == null ? 0L : value.longValue();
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
                UserInfo seller = validateImportedSeller(resolveSeller(row, currentUser), row, currentUser);
                String status = normalizeProductStatus(firstValue(row, "status", "商品状态"));
                String listingType = normalizeListingType(firstValue(row, "listingtype", "listing_type", "发布类型", "商品类型"));
                String auditComment = StringUtils.hasText(firstValue(row, "auditcomment", "审核说明"))
                    ? firstValue(row, "auditcomment", "审核说明").trim()
                    : "批量导入";
                boolean singleItem = normalizeSingleItem(firstValue(row, "singleitem", "issingle", "单件商品", "是否单件"));
                int totalQuantity = resolveImportedTotalQuantity(row, singleItem);
                int soldQuantity = parseNonNegativeInt(firstValue(row, "soldquantity", "sold", "已售数量"), 0, "已售数量");
                int reservedQuantity = parseNonNegativeInt(firstValue(row, "reservedquantity", "reserved", "锁定数量"), 0, "锁定数量");
                productService.validateCommittedInventoryKeepsSaleListing(listingType, soldQuantity, reservedQuantity);

                if (soldQuantity + reservedQuantity > totalQuantity) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "已售数量与锁定数量之和不能超过商品总数量");
                }
                if (StatusValues.PRODUCT_SOLD.equals(status) && soldQuantity != totalQuantity) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "已售商品的已售数量必须等于商品总数量");
                }

                Product product = Product.builder()
                    .productName(productName.trim())
                    .description(trimToNull(firstValue(row, "description", "商品描述", "描述")))
                    .price(price)
                    .totalQuantity(totalQuantity)
                    .soldQuantity(soldQuantity)
                    .reservedQuantity(reservedQuantity)
                    .seller(seller)
                    .category(category)
                    .listingType(listingType)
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

    private UserInfo validateImportedSeller(UserInfo seller, Map<String, String> row, UserInfo currentUser) {
        String sellerUsername = firstValue(row, "sellerusername", "seller", "sellername", "鍗栧璐﹀彿");
        if (!StringUtils.hasText(sellerUsername) && StatusValues.ROLE_ADMIN.equals(currentUser.getRole())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "管理员导入商品时必须明确指定普通用户卖家账号");
        }
        if (!StatusValues.ROLE_USER.equals(seller.getRole())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "商品卖家必须是普通用户账号");
        }
        return seller;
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

    private String normalizeListingType(String value) {
        if (!StringUtils.hasText(value)) {
            return StatusValues.PRODUCT_LISTING_SALE;
        }
        String normalized = value.trim();
        return switch (normalized.toUpperCase()) {
            case "SALE", "SELL", "出售" -> StatusValues.PRODUCT_LISTING_SALE;
            case "WANTED", "WANT", "求购", "蹲单" -> StatusValues.PRODUCT_LISTING_WANTED;
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "不支持的发布类型：" + value);
        };
    }

    private boolean normalizeSingleItem(String value) {
        if (!StringUtils.hasText(value)) {
            return true;
        }
        String normalized = value.trim().toLowerCase();
        return switch (normalized) {
            case "true", "1", "yes", "y", "single", "单件", "是" -> true;
            case "false", "0", "no", "n", "multi", "multiple", "多件", "否" -> false;
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "不支持的单件标记：" + value);
        };
    }

    private int resolveImportedTotalQuantity(Map<String, String> row, boolean singleItem) {
        String totalQuantityValue = firstValue(row, "totalquantity", "quantity", "stock", "总数量", "库存");
        if (singleItem && StringUtils.hasText(totalQuantityValue)) {
            int inferredQuantity = parseNonNegativeInt(totalQuantityValue, 1, "商品总数量");
            return inferredQuantity <= 1 ? 1 : inferredQuantity;
        }
        if (singleItem) {
            return 1;
        }
        int totalQuantity = parseNonNegativeInt(totalQuantityValue, 0, "商品总数量");
        if (totalQuantity < 2) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "多件商品的总数量至少为 2");
        }
        return totalQuantity;
    }

    private int parseNonNegativeInt(String value, int defaultValue, String fieldName) {
        if (!StringUtils.hasText(value)) {
            return defaultValue;
        }
        try {
            int number = Integer.parseInt(value.trim());
            if (number < 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + "不能小于 0");
            }
            return number;
        } catch (NumberFormatException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + "必须是非负整数");
        }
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

        CSVFormat csvFormat = CSVFormat.DEFAULT.builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setIgnoreEmptyLines(true)
            .setTrim(false)
            .build();

        try (
            InputStreamReader reader = new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8);
            CSVParser parser = csvFormat.parse(reader)
        ) {
            List<String> rawHeaders = parser.getHeaderNames();
            if (rawHeaders == null || rawHeaders.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "CSV 文件缺少表头");
            }
            List<String> headers = rawHeaders.stream()
                .map(this::normalizeHeader)
                .toList();
            List<Map<String, String>> rows = new ArrayList<>();
            for (CSVRecord record : parser) {
                Map<String, String> row = new LinkedHashMap<>();
                for (int index = 0; index < headers.size(); index++) {
                    String value = index < record.size() ? record.get(index) : "";
                    row.put(headers.get(index), value == null ? "" : value.trim());
                }
                rows.add(row);
            }
            return rows;
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CSV 文件读取失败");
        }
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

    private record ProductCountAccumulator(Long id, String name, long count) {
    }

    private record UserTradeAccumulator(Long id, String name, BigDecimal amount) {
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
