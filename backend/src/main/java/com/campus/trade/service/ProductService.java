package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AdminDtos;
import com.campus.trade.dto.CategoryDtos;
import com.campus.trade.dto.ProductDtos;
import com.campus.trade.dto.UserDtos;
import com.campus.trade.model.ChatConversation;
import com.campus.trade.model.Category;
import com.campus.trade.model.Product;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.ChatConversationRepository;
import com.campus.trade.repository.ChatMessageRepository;
import com.campus.trade.repository.OrderItemRepository;
import com.campus.trade.repository.OrderStatusLogRepository;
import com.campus.trade.repository.ProductAuditLogRepository;
import com.campus.trade.repository.ProductRepository;
import com.campus.trade.repository.ReportRepository;
import com.campus.trade.repository.ReviewRepository;
import com.campus.trade.repository.TradeOrderRepository;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryService categoryService;
    private final OrderItemRepository orderItemRepository;
    private final TradeOrderRepository tradeOrderRepository;
    private final OrderStatusLogRepository orderStatusLogRepository;
    private final ReviewRepository reviewRepository;
    private final ReportRepository reportRepository;
    private final ChatConversationRepository chatConversationRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ProductAuditLogRepository productAuditLogRepository;
    private final SellerRatingService sellerRatingService;
    private final UserService userService;
    private final ProductAuditLogService productAuditLogService;
    private final UserNotificationService userNotificationService;
    private final OracleAnalyticsService oracleAnalyticsService;

    public List<ProductDtos.ProductCard> listProducts(String keyword,
                                                      Long categoryId,
                                                      String status,
                                                      String listingType,
                                                      boolean mine,
                                                      UserInfo currentUser,
                                                      String sortBy,
                                                      String sortDir) {
        String normalizedKeyword = StringUtils.hasText(keyword) ? keyword.trim() : null;
        String normalizedListingType = normalizeListListingType(listingType);
        if (mine && currentUser == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "请先登录后再查看我的商品");
        }
        Long sellerId = mine ? currentUser.getUserId() : null;
        String effectiveStatus;
        if (mine || isAdmin(currentUser)) {
            effectiveStatus = normalizeListStatus(status);
        } else {
            effectiveStatus = StatusValues.PRODUCT_ON_SALE;
        }

        List<Product> products = productRepository.search(
            effectiveStatus,
            normalizedListingType,
            categoryId,
            sellerId,
            normalizedKeyword
        );
        if (!mine && !isAdmin(currentUser)) {
            products = products.stream()
                .filter(this::isPubliclyAvailableProduct)
                .toList();
        }

        Map<Long, SellerRatingService.SellerRatingSummary> ratingSummaries = sellerRatingService.summariesForSellers(
            products.stream().map(product -> product.getSeller().getUserId()).distinct().toList()
        );
        return sortProductCards(
            products.stream().map(product -> toCard(product, ratingSummaries.get(product.getSeller().getUserId()))).toList(),
            sortBy,
            sortDir
        );
    }

    public ProductDtos.ProductDetail getProduct(Long productId, UserInfo currentUser) {
        Product product = requireProduct(productId);
        if (!canViewProduct(product, currentUser)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "商品不存在或不可查看");
        }
        return toDetail(product, currentUser);
    }

    @Transactional
    public ProductDtos.ProductDetail createProduct(UserInfo currentUser, ProductDtos.ProductForm form) {
        validateMarketplacePublisher(currentUser);
        Category category = categoryService.requireCategory(form.getCategoryId());
        Product product = Product.builder()
            .productName(form.getProductName().trim())
            .description(normalizeText(form.getDescription()))
            .price(form.getPrice())
            .seller(currentUser)
            .category(category)
            .listingType(normalizeListingType(form.getListingType()))
            .totalQuantity(normalizeTotalQuantity(form))
            .soldQuantity(0)
            .reservedQuantity(0)
            .status(StatusValues.PRODUCT_PENDING)
            .auditComment("等待管理员审核")
            .build();
        fillImage(product, form);
        Product saved = productRepository.save(product);
        productAuditLogService.record(saved, currentUser, "CREATE", null, saved.getStatus(), saved.getAuditComment());
        return toDetail(saved, currentUser);
    }

    @Transactional
    public ProductDtos.ProductDetail updateProduct(Long productId, UserInfo currentUser, ProductDtos.ProductForm form) {
        Product product = requireProductForUpdate(productId);
        if (!canManageProduct(product, currentUser)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "没有权限修改该商品");
        }
        if (StatusValues.PRODUCT_SOLD.equals(product.getStatus()) && !isAdmin(currentUser)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "已售商品不能修改");
        }

        String targetListingType = normalizeListingType(form.getListingType());
        int targetTotalQuantity = normalizeTotalQuantity(form);
        validateInventoryAdjustment(product, targetTotalQuantity);
        validateCommittedInventoryKeepsSaleListing(targetListingType, product.getSoldQuantity(), product.getReservedQuantity());

        String previousStatus = product.getStatus();
        product.setProductName(form.getProductName().trim());
        product.setDescription(normalizeText(form.getDescription()));
        product.setPrice(form.getPrice());
        product.setCategory(categoryService.requireCategory(form.getCategoryId()));
        product.setListingType(targetListingType);
        product.setTotalQuantity(targetTotalQuantity);

        if (!isAdmin(currentUser)) {
            product.setStatus(StatusValues.PRODUCT_PENDING);
            product.setAuditComment("修改后等待重新审核");
        }

        fillImage(product, form);
        Product saved = productRepository.save(product);
        productAuditLogService.record(saved, currentUser, "UPDATE", previousStatus, saved.getStatus(), saved.getAuditComment());
        return toDetail(saved, currentUser);
    }

    @Transactional
    public void deleteProduct(Long productId, UserInfo currentUser) {
        Product product = requireProduct(productId);
        if (!canManageProduct(product, currentUser)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "没有权限下架该商品");
        }
        setProductStatus(product, StatusValues.PRODUCT_OFFLINE, "商品已下架", "OFFLINE", currentUser);
    }

    @Transactional
    public void adminDeleteProduct(Long productId, UserInfo currentUser) {
        Product product = requireProduct(productId);
        if (!isAdmin(currentUser)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "只有管理员可以永久删除商品");
        }
        validateAdminDeleteDependencies(productId);

        deleteConversationSnapshots(productId);
        reportRepository.deleteByProductId(productId);
        reviewRepository.deleteByProductId(productId);
        deleteOrdersByProduct(productId);
        productAuditLogRepository.deleteByProductId(productId);
        productRepository.delete(product);
    }

    @Transactional
    public ProductDtos.ProductDetail auditProduct(Long productId, AdminDtos.AuditRequest request, UserInfo currentUser) {
        Product product = requireProduct(productId);
        if (!StatusValues.PRODUCT_PENDING.equals(product.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "仅待审核商品可执行审核操作");
        }
        boolean approved = Boolean.TRUE.equals(request.getApproved());
        String comment = StringUtils.hasText(request.getAuditComment())
            ? request.getAuditComment().trim()
            : (approved ? "审核通过" : "审核未通过");
        setProductStatus(
            product,
            approved ? StatusValues.PRODUCT_ON_SALE : StatusValues.PRODUCT_REJECTED,
            comment,
            "AUDIT",
            currentUser
        );
        notifyProductAuditResult(product, approved, comment);
        return toDetail(product, currentUser);
    }

    @Transactional(readOnly = true)
    public ProductImagePayload loadImage(Long productId, UserInfo currentUser) {
        Product product = requireProduct(productId);
        if (!canViewProduct(product, currentUser)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "图片不存在");
        }
        if (product.getProductImage() == null || product.getProductImage().length == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "商品未上传图片");
        }
        return new ProductImagePayload(product.getImageType(), product.getProductImage());
    }

    public Product requireProduct(Long productId) {
        return productRepository.findByProductId(productId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "商品不存在"));
    }

    public Product requireProductForUpdate(Long productId) {
        return productRepository.findLockedByProductId(productId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "商品不存在"));
    }

    public List<ProductDtos.ProductCard> pendingProducts() {
        List<Product> products = productRepository.search(StatusValues.PRODUCT_PENDING, null, null, null, null);
        Map<Long, SellerRatingService.SellerRatingSummary> ratingSummaries = sellerRatingService.summariesForSellers(
            products.stream().map(product -> product.getSeller().getUserId()).distinct().toList()
        );
        return products.stream()
            .map(product -> toCard(product, ratingSummaries.get(product.getSeller().getUserId())))
            .toList();
    }

    public List<ProductDtos.ProductCard> adminProducts(String keyword,
                                                       Long categoryId,
                                                       String status,
                                                       String sortBy,
                                                       String sortDir) {
        return adminProducts(keyword, categoryId, status, sortBy, sortDir, null, null);
    }

    public List<ProductDtos.ProductCard> adminProducts(String keyword,
                                                       Long categoryId,
                                                       String status,
                                                       String sortBy,
                                                       String sortDir,
                                                       LocalDateTime startTime,
                                                       LocalDateTime endTime) {
        TimeRangeFilterSupport.validate(startTime, endTime);
        String normalizedKeyword = StringUtils.hasText(keyword) ? keyword.trim() : null;
        String normalizedStatus = StringUtils.hasText(status) ? status.trim() : null;
        List<Product> products = productRepository.search(normalizedStatus, null, categoryId, null, null);
        Map<Long, SellerRatingService.SellerRatingSummary> ratingSummaries = sellerRatingService.summariesForSellers(
            products.stream().map(product -> product.getSeller().getUserId()).distinct().toList()
        );
        return sortProductCards(products.stream()
            .map(product -> toCard(product, ratingSummaries.get(product.getSeller().getUserId())))
            .filter(card -> matchesAdminProductKeyword(card, normalizedKeyword))
            .filter(card -> matchesCreateTime(card, startTime, endTime))
            .toList(), sortBy, sortDir);
    }

    @Transactional
    public void setProductStatus(Product product,
                                 String status,
                                 String auditComment,
                                 String actionType,
                                 UserInfo operator) {
        String previousStatus = product.getStatus();
        product.setStatus(status);
        product.setAuditComment(auditComment);
        Product saved = productRepository.save(product);
        productAuditLogService.record(saved, operator, actionType, previousStatus, status, auditComment);
    }

    @Transactional
    public void reserveQuantity(Product product, int quantity, UserInfo operator) {
        validateSaleListing(product);
        InventorySnapshot inventory = snapshot(product);
        if (!StatusValues.PRODUCT_ON_SALE.equals(product.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "当前商品不可购买");
        }
        if (quantity < 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "购买数量至少为 1");
        }
        if (inventory.singleItem() && quantity != 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "单件商品只能购买 1 件");
        }
        if (quantity > inventory.availableQuantity()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "商品剩余可售数量不足");
        }

        product.setReservedQuantity(inventory.reservedQuantity() + quantity);
        Product saved = productRepository.save(product);
        productAuditLogService.record(
            saved,
            operator,
            "ORDER_CREATED",
            saved.getStatus(),
            saved.getStatus(),
            buildReserveMessage(snapshot(saved), quantity)
        );
    }

    @Transactional
    public void releaseReservedQuantity(Product product, int quantity, UserInfo operator) {
        InventorySnapshot inventory = snapshot(product);
        if (quantity < 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "释放数量至少为 1");
        }
        if (quantity > inventory.reservedQuantity()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "商品锁定库存不足，无法取消订单");
        }

        String previousStatus = product.getStatus();
        product.setReservedQuantity(inventory.reservedQuantity() - quantity);
        if (StatusValues.PRODUCT_SOLD.equals(previousStatus) && quantity(product.getSoldQuantity()) < quantity(product.getTotalQuantity())) {
            product.setStatus(StatusValues.PRODUCT_ON_SALE);
        }

        Product saved = productRepository.save(product);
        productAuditLogService.record(
            saved,
            operator,
            "ORDER_CANCELLED",
            previousStatus,
            saved.getStatus(),
            buildReleaseMessage(snapshot(saved), quantity)
        );
    }

    @Transactional
    public void completeSale(Product product, int quantity, UserInfo operator) {
        validateSaleListing(product);
        InventorySnapshot inventory = snapshot(product);
        if (quantity < 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "成交数量至少为 1");
        }
        if (quantity > inventory.reservedQuantity()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "商品锁定库存不足，无法完成订单");
        }
        if (inventory.soldQuantity() + quantity > inventory.totalQuantity()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "商品库存数据异常，成交数量超过总库存");
        }

        String previousStatus = product.getStatus();
        product.setReservedQuantity(inventory.reservedQuantity() - quantity);
        product.setSoldQuantity(inventory.soldQuantity() + quantity);

        InventorySnapshot updated = snapshot(product);
        if (updated.availableQuantity() == 0 && updated.soldQuantity() == updated.totalQuantity()) {
            product.setStatus(StatusValues.PRODUCT_SOLD);
            product.setAuditComment(updated.singleItem() ? "单件商品已完成交易" : "商品库存已全部售出");
        }

        Product saved = productRepository.save(product);
        productAuditLogService.record(
            saved,
            operator,
            "ORDER_COMPLETED",
            previousStatus,
            saved.getStatus(),
            buildCompleteMessage(snapshot(saved), quantity)
        );
    }

    @Transactional
    public ProductDtos.ProductDetail adminUpdateStatus(Long productId,
                                                       AdminDtos.ProductStatusUpdateRequest request,
                                                       UserInfo currentUser) {
        Product product = requireProduct(productId);
        String targetStatus = normalizeAdminStatus(request.getStatus());
        if (StatusValues.PRODUCT_SOLD.equals(product.getStatus()) && !StatusValues.PRODUCT_OFFLINE.equals(targetStatus)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "已售商品只能维持已售状态或由管理员下架");
        }
        setProductStatus(
            product,
            targetStatus,
            StringUtils.hasText(request.getAuditComment()) ? request.getAuditComment().trim() : "管理员更新商品状态",
            "ADMIN_STATUS",
            currentUser
        );
        notifyProductStatusChanged(product, targetStatus, product.getAuditComment());
        return toDetail(product, currentUser);
    }

    public int availableQuantity(Product product) {
        return snapshot(product).availableQuantity();
    }

    public boolean isSingleItem(Product product) {
        return snapshot(product).singleItem();
    }

    public boolean isSaleListing(Product product) {
        return StatusValues.PRODUCT_LISTING_SALE.equals(listingTypeOrDefault(product));
    }

    public boolean isWantedListing(Product product) {
        return StatusValues.PRODUCT_LISTING_WANTED.equals(listingTypeOrDefault(product));
    }

    public record ProductImagePayload(String imageType, byte[] content) {
    }

    private ProductDtos.ProductCard toCard(Product product, SellerRatingService.SellerRatingSummary ratingSummary) {
        SellerRatingService.SellerRatingSummary effectiveSummary = ratingSummary == null
            ? SellerRatingService.SellerRatingSummary.empty()
            : ratingSummary;
        InventorySnapshot inventory = snapshot(product);
        return new ProductDtos.ProductCard(
            product.getProductId(),
            product.getProductName(),
            product.getDescription(),
            product.getPrice(),
            product.getStatus(),
            listingTypeOrDefault(product),
            product.getCreateTime(),
            product.getAuditComment(),
            product.getCategory().getCategoryId(),
            product.getCategory().getCategoryName(),
            product.getSeller().getUserId(),
            product.getSeller().getUsername(),
            effectiveSummary.rating(),
            effectiveSummary.ratingCount(),
            product.getProductImage() != null && product.getProductImage().length > 0,
            inventory.singleItem(),
            inventory.totalQuantity(),
            inventory.soldQuantity(),
            inventory.reservedQuantity(),
            inventory.availableQuantity()
        );
    }

    private ProductDtos.ProductDetail toDetail(Product product, UserInfo currentUser) {
        UserDtos.UserProfile seller = userService.toProfileWithAiInsight(product.getSeller());
        InventorySnapshot inventory = snapshot(product);
        Integer databaseAvailableQuantity = oracleAnalyticsService.productAvailableQuantity(product.getProductId());
        return new ProductDtos.ProductDetail(
            product.getProductId(),
            product.getProductName(),
            product.getDescription(),
            product.getPrice(),
            product.getStatus(),
            listingTypeOrDefault(product),
            product.getCreateTime(),
            product.getAuditComment(),
            new CategoryDtos.CategoryView(product.getCategory().getCategoryId(), product.getCategory().getCategoryName()),
            seller,
            product.getProductImage() != null && product.getProductImage().length > 0,
            inventory.singleItem(),
            inventory.totalQuantity(),
            inventory.soldQuantity(),
            inventory.reservedQuantity(),
            databaseAvailableQuantity == null ? inventory.availableQuantity() : databaseAvailableQuantity,
            productAuditLogService.listLogs(product.getProductId()),
            canReviewProduct(product, currentUser)
        );
    }

    private boolean canViewProduct(Product product, UserInfo currentUser) {
        if ((StatusValues.PRODUCT_ON_SALE.equals(product.getStatus()) || StatusValues.PRODUCT_SOLD.equals(product.getStatus()))
            && hasMarketplaceSeller(product)) {
            return true;
        }
        return canManageProduct(product, currentUser)
            || isAdmin(currentUser)
            || hasBuyerOrderAccess(product, currentUser)
            || hasReportAccess(product, currentUser);
    }

    public boolean hasMarketplaceSeller(Product product) {
        return product != null && isMarketplaceSeller(product.getSeller());
    }

    private boolean isPubliclyAvailableProduct(Product product) {
        return hasMarketplaceSeller(product)
            && StatusValues.PRODUCT_ON_SALE.equals(product.getStatus())
            && availableQuantity(product) > 0;
    }

    private boolean canManageProduct(Product product, UserInfo currentUser) {
        return currentUser != null
            && (isAdmin(currentUser) || product.getSeller().getUserId().equals(currentUser.getUserId()));
    }

    private boolean hasBuyerOrderAccess(Product product, UserInfo currentUser) {
        return currentUser != null
            && StatusValues.ROLE_USER.equals(currentUser.getRole())
            && tradeOrderRepository.hasBuyerOrder(currentUser.getUserId(), product.getProductId());
    }

    private boolean hasReportAccess(Product product, UserInfo currentUser) {
        return currentUser != null
            && StatusValues.ROLE_USER.equals(currentUser.getRole())
            && reportRepository.countByReporterAndProduct(currentUser.getUserId(), product.getProductId()) > 0;
    }

    private boolean canReviewProduct(Product product, UserInfo currentUser) {
        if (currentUser == null || isAdmin(currentUser) || !StatusValues.ROLE_USER.equals(currentUser.getRole())) {
            return false;
        }
        if (!isSaleListing(product) || product.getSeller().getUserId().equals(currentUser.getUserId())) {
            return false;
        }
        if (!tradeOrderRepository.hasCompletedPurchase(currentUser.getUserId(), product.getProductId())) {
            return false;
        }
        return reviewRepository.countByUserUserIdAndProductProductId(currentUser.getUserId(), product.getProductId()) == 0;
    }

    private boolean isAdmin(UserInfo currentUser) {
        return currentUser != null && StatusValues.ROLE_ADMIN.equals(currentUser.getRole());
    }

    private boolean isMarketplaceSeller(UserInfo user) {
        return user != null && StatusValues.ROLE_USER.equals(user.getRole());
    }

    private void validateMarketplacePublisher(UserInfo currentUser) {
        if (currentUser == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "请先登录后再发布商品");
        }
        if (!isMarketplaceSeller(currentUser)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "管理员账号仅用于维护系统，不能直接发布商品");
        }
    }

    private void fillImage(Product product, ProductDtos.ProductForm form) {
        if (form.getImage() == null || form.getImage().isEmpty()) {
            return;
        }
        try {
            product.setProductImage(form.getImage().getBytes());
            product.setImageType(form.getImage().getContentType());
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "商品图片读取失败");
        }
    }

    private int normalizeTotalQuantity(ProductDtos.ProductForm form) {
        boolean singleItem = !Boolean.FALSE.equals(form.getSingleItem());
        if (form.getSingleItem() == null && form.getTotalQuantity() != null && form.getTotalQuantity() > 1) {
            singleItem = false;
        }
        if (singleItem) {
            return 1;
        }
        Integer totalQuantity = form.getTotalQuantity();
        if (totalQuantity == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "多件商品必须填写发布数量");
        }
        if (totalQuantity < 2) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "多件商品的发布数量至少为 2");
        }
        return totalQuantity;
    }

    private void validateInventoryAdjustment(Product product, int targetTotalQuantity) {
        InventorySnapshot inventory = snapshot(product);
        int committedQuantity = inventory.soldQuantity() + inventory.reservedQuantity();
        if (targetTotalQuantity < committedQuantity) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "商品总数量不能小于已成交与已锁定数量之和，当前至少需要保留 " + committedQuantity + " 件"
            );
        }
    }

    void validateListingTypeInventoryCompatibility(String listingType, Integer soldQuantity, Integer reservedQuantity) {
        String normalizedListingType = normalizeListingType(listingType);
        int normalizedSoldQuantity = Math.max(quantity(soldQuantity), 0);
        int normalizedReservedQuantity = Math.max(quantity(reservedQuantity), 0);
        if (!StatusValues.PRODUCT_LISTING_SALE.equals(normalizedListingType)
            && (normalizedSoldQuantity > 0 || normalizedReservedQuantity > 0)) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "商品已有已成交或锁定库存，发布类型必须保持为出售。请先完成或取消相关订单后再改为求购"
            );
        }
    }

    void validateCommittedInventoryKeepsSaleListing(String listingType, Integer soldQuantity, Integer reservedQuantity) {
        String normalizedListingType = normalizeListingType(listingType);
        int normalizedSoldQuantity = Math.max(quantity(soldQuantity), 0);
        int normalizedReservedQuantity = Math.max(quantity(reservedQuantity), 0);
        if (!StatusValues.PRODUCT_LISTING_SALE.equals(normalizedListingType)
            && (normalizedSoldQuantity > 0 || normalizedReservedQuantity > 0)) {
            throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "商品已有已成交或锁定库存，发布类型必须保持为出售。请先完成或取消相关订单后再改为求购"
            );
        }
    }

    private String normalizeAdminStatus(String status) {
        if (!StringUtils.hasText(status)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "商品状态不能为空");
        }
        String normalized = status.trim();
        if (List.of(
            StatusValues.PRODUCT_PENDING,
            StatusValues.PRODUCT_ON_SALE,
            StatusValues.PRODUCT_OFFLINE,
            StatusValues.PRODUCT_REJECTED
        ).contains(normalized)) {
            return normalized;
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "管理员只能将商品状态设置为待审核、在售、下架或已驳回");
    }

    private String normalizeListStatus(String status) {
        if (!StringUtils.hasText(status)) {
            return null;
        }
        String normalized = status.trim();
        return "全部".equals(normalized) ? null : normalized;
    }

    private String normalizeListListingType(String listingType) {
        if (!StringUtils.hasText(listingType)) {
            return null;
        }
        return normalizeListingType(listingType);
    }

    private String normalizeListingType(String listingType) {
        if (!StringUtils.hasText(listingType)) {
            return StatusValues.PRODUCT_LISTING_SALE;
        }
        String normalized = listingType.trim();
        return switch (normalized.toUpperCase()) {
            case "SALE", "SELL", "出售" -> StatusValues.PRODUCT_LISTING_SALE;
            case "WANTED", "WANT", "求购", "蹲单" -> StatusValues.PRODUCT_LISTING_WANTED;
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "不支持的发布类型");
        };
    }

    private String normalizeText(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private List<ProductDtos.ProductCard> sortProductCards(List<ProductDtos.ProductCard> cards,
                                                           String sortBy,
                                                           String sortDir) {
        String normalizedSortKey = normalizeSortKey(sortBy, "createTime");
        boolean ascending = isAscending(sortDir);
        Comparator<ProductDtos.ProductCard> comparator = switch (normalizedSortKey) {
            case "productName" -> Comparator.comparing(ProductDtos.ProductCard::productName, String.CASE_INSENSITIVE_ORDER);
            case "price" -> Comparator.comparing(ProductDtos.ProductCard::price);
            case "sellerName" -> Comparator.comparing(ProductDtos.ProductCard::sellerName, String.CASE_INSENSITIVE_ORDER);
            case "categoryName" -> Comparator.comparing(ProductDtos.ProductCard::categoryName, String.CASE_INSENSITIVE_ORDER);
            case "status" -> Comparator.comparing(ProductDtos.ProductCard::status, String.CASE_INSENSITIVE_ORDER);
            case "sellerRating" -> sellerRatingComparator(ascending);
            case "availableQuantity" -> Comparator.comparing(ProductDtos.ProductCard::availableQuantity);
            default -> Comparator.comparing(ProductDtos.ProductCard::createTime);
        };

        if (!ascending && !"sellerRating".equals(normalizedSortKey)) {
            comparator = comparator.reversed();
        }

        return cards.stream().sorted(comparator).toList();
    }

    private boolean matchesCreateTime(ProductDtos.ProductCard card, LocalDateTime startTime, LocalDateTime endTime) {
        if (startTime == null && endTime == null) {
            return true;
        }
        return TimeRangeFilterSupport.contains(card.createTime(), startTime, endTime);
    }

    private boolean matchesAdminProductKeyword(ProductDtos.ProductCard card, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return true;
        }
        String normalizedKeyword = keyword.toLowerCase();
        return contains(card.productName(), normalizedKeyword)
            || contains(card.description(), normalizedKeyword)
            || contains(card.sellerName(), normalizedKeyword)
            || contains(card.categoryName(), normalizedKeyword)
            || String.valueOf(card.productId()).contains(normalizedKeyword);
    }

    private String normalizeSortKey(String sortBy, String defaultValue) {
        return StringUtils.hasText(sortBy) ? sortBy.trim() : defaultValue;
    }

    private boolean isAscending(String sortDir) {
        return "asc".equalsIgnoreCase(sortDir);
    }

    private Comparator<ProductDtos.ProductCard> sellerRatingComparator(boolean ascending) {
        Comparator<Double> ratingValueComparator = ascending
            ? Comparator.nullsLast(Comparator.naturalOrder())
            : Comparator.nullsLast(Comparator.reverseOrder());
        return Comparator
            .comparing((ProductDtos.ProductCard card) -> card.sellerRating() == null)
            .thenComparing(ProductDtos.ProductCard::sellerRating, ratingValueComparator)
            .thenComparing(ProductDtos.ProductCard::sellerRatingCount, Comparator.reverseOrder())
            .thenComparing(ProductDtos.ProductCard::createTime, Comparator.reverseOrder());
    }

    private boolean contains(String value, String keyword) {
        return value != null && value.toLowerCase().contains(keyword);
    }

    private InventorySnapshot snapshot(Product product) {
        int totalQuantity = Math.max(quantity(product.getTotalQuantity()), 1);
        int soldQuantity = Math.max(quantity(product.getSoldQuantity()), 0);
        if (soldQuantity > totalQuantity) {
            soldQuantity = totalQuantity;
        }
        int reservedLimit = Math.max(totalQuantity - soldQuantity, 0);
        int reservedQuantity = Math.max(quantity(product.getReservedQuantity()), 0);
        if (reservedQuantity > reservedLimit) {
            reservedQuantity = reservedLimit;
        }
        int availableQuantity = Math.max(totalQuantity - soldQuantity - reservedQuantity, 0);
        return new InventorySnapshot(
            totalQuantity,
            soldQuantity,
            reservedQuantity,
            availableQuantity,
            totalQuantity == 1
        );
    }

    private int quantity(Integer value) {
        return value == null ? 0 : value;
    }

    private String listingTypeOrDefault(Product product) {
        if (product == null || !StringUtils.hasText(product.getListingType())) {
            return StatusValues.PRODUCT_LISTING_SALE;
        }
        return product.getListingType().trim();
    }

    private void validateSaleListing(Product product) {
        if (!isSaleListing(product)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "求购商品暂不支持直接下单，请先联系发布者");
        }
    }

    private String buildReserveMessage(InventorySnapshot inventory, int quantity) {
        if (inventory.singleItem()) {
            return "单件商品已被下单锁定，等待交易完成";
        }
        return "已锁定 " + quantity + " 件，剩余可售 " + inventory.availableQuantity() + " / " + inventory.totalQuantity() + " 件";
    }

    private String buildReleaseMessage(InventorySnapshot inventory, int quantity) {
        if (inventory.singleItem()) {
            return "订单取消后，单件商品恢复可售";
        }
        return "已释放 " + quantity + " 件锁定库存，剩余可售 " + inventory.availableQuantity() + " / " + inventory.totalQuantity() + " 件";
    }

    private String buildCompleteMessage(InventorySnapshot inventory, int quantity) {
        if (inventory.singleItem()) {
            return "单件商品交易完成，商品已售出";
        }
        if (inventory.availableQuantity() == 0 && inventory.soldQuantity() == inventory.totalQuantity()) {
            return "本次成交 " + quantity + " 件后库存全部售出";
        }
        return "本次成交 " + quantity + " 件，累计已售 " + inventory.soldQuantity() + " / " + inventory.totalQuantity()
            + " 件，剩余可售 " + inventory.availableQuantity() + " 件";
    }

    private void deleteConversationSnapshots(Long productId) {
        List<ChatConversation> conversations = chatConversationRepository.findAllByProductProductId(productId);
        if (conversations.isEmpty()) {
            return;
        }

        List<Long> conversationIds = conversations.stream()
            .map(ChatConversation::getConversationId)
            .toList();
        chatMessageRepository.deleteByConversationIds(conversationIds);
        chatConversationRepository.deleteAllInBatch(conversations);
    }

    private void deleteOrdersByProduct(Long productId) {
        List<Long> orderIds = orderItemRepository.findOrderIdsByProductId(productId);
        if (orderIds.isEmpty()) {
            return;
        }

        orderStatusLogRepository.deleteByOrderIds(orderIds);
        orderItemRepository.deleteByOrderIds(orderIds);
        tradeOrderRepository.deleteByOrderIds(orderIds);
    }

    private void validateAdminDeleteDependencies(Long productId) {
        List<String> dependencies = new ArrayList<>();
        long orderCount = orderItemRepository.countByProductProductId(productId);
        long conversationCount = chatConversationRepository.countByProductProductId(productId);
        long reportCount = reportRepository.countByProductProductId(productId);
        long reviewCount = reviewRepository.countByProductProductId(productId);

        if (orderCount > 0) {
            dependencies.add("订单 " + orderCount + " 条");
        }
        if (conversationCount > 0) {
            dependencies.add("聊天会话 " + conversationCount + " 条");
        }
        if (reportCount > 0) {
            dependencies.add("举报记录 " + reportCount + " 条");
        }
        if (reviewCount > 0) {
            dependencies.add("评价记录 " + reviewCount + " 条");
        }

        if (!dependencies.isEmpty()) {
            throw new ApiException(
                HttpStatus.CONFLICT,
                "该商品仍有关联历史数据（" + String.join("、", dependencies) + "），已阻止硬删除，请改为下架或先完成归档"
            );
        }
    }

    private void notifyProductAuditResult(Product product, boolean approved, String comment) {
        userNotificationService.notifyUser(
            product.getSeller(),
            approved ? "商品审核已通过" : "商品审核未通过",
            "你的商品《" + product.getProductName() + "》审核结果为" + product.getStatus()
                + (StringUtils.hasText(comment) ? "，说明：" + comment : ""),
            StatusValues.USER_NOTIFICATION_PRODUCT_AUDIT,
            product.getProductId(),
            "/products/" + product.getProductId()
        );
    }

    private void notifyProductStatusChanged(Product product, String targetStatus, String comment) {
        userNotificationService.notifyUser(
            product.getSeller(),
            buildProductStatusTitle(targetStatus),
            "你的商品《" + product.getProductName() + "》状态已更新为" + targetStatus
                + (StringUtils.hasText(comment) ? "，说明：" + comment : ""),
            StatusValues.USER_NOTIFICATION_PRODUCT_AUDIT,
            product.getProductId(),
            "/products/" + product.getProductId()
        );
    }

    private String buildProductStatusTitle(String targetStatus) {
        if (StatusValues.PRODUCT_ON_SALE.equals(targetStatus)) {
            return "商品已上架";
        }
        if (StatusValues.PRODUCT_OFFLINE.equals(targetStatus)) {
            return "商品已下架";
        }
        if (StatusValues.PRODUCT_REJECTED.equals(targetStatus)) {
            return "商品审核未通过";
        }
        if (StatusValues.PRODUCT_PENDING.equals(targetStatus)) {
            return "商品等待审核";
        }
        if (StatusValues.PRODUCT_SOLD.equals(targetStatus)) {
            return "商品已售出";
        }
        return "商品状态已更新";
    }

    private record InventorySnapshot(
        int totalQuantity,
        int soldQuantity,
        int reservedQuantity,
        int availableQuantity,
        boolean singleItem
    ) {
    }
}
