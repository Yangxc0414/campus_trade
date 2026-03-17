package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AdminDtos;
import com.campus.trade.dto.CategoryDtos;
import com.campus.trade.dto.ProductDtos;
import com.campus.trade.dto.UserDtos;
import com.campus.trade.model.Category;
import com.campus.trade.model.Product;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.ProductRepository;
import com.campus.trade.repository.ReviewRepository;
import java.io.IOException;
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
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryService categoryService;
    private final ReviewRepository reviewRepository;
    private final UserService userService;
    private final ProductAuditLogService productAuditLogService;

    public List<ProductDtos.ProductCard> listProducts(String keyword,
                                                      Long categoryId,
                                                      String status,
                                                      boolean mine,
                                                      UserInfo currentUser,
                                                      String sortBy,
                                                      String sortDir) {
        String normalizedKeyword = StringUtils.hasText(keyword) ? keyword.trim() : null;
        if (mine && currentUser == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "请先登录后再查看我的商品");
        }
        Long sellerId = mine ? currentUser.getUserId() : null;
        String effectiveStatus;
        if (mine) {
            effectiveStatus = normalizeListStatus(status);
        } else if (isAdmin(currentUser)) {
            effectiveStatus = normalizeListStatus(status);
        } else {
            effectiveStatus = StatusValues.PRODUCT_ON_SALE;
        }

        return sortProductCards(productRepository.search(effectiveStatus, categoryId, sellerId, normalizedKeyword)
            .stream()
            .map(this::toCard)
            .toList(), sortBy, sortDir);
    }

    public ProductDtos.ProductDetail getProduct(Long productId, UserInfo currentUser) {
        Product product = requireProduct(productId);
        if (!canViewProduct(product, currentUser)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "商品不存在或不可查看");
        }
        return toDetail(product);
    }

    @Transactional
    public ProductDtos.ProductDetail createProduct(UserInfo currentUser, ProductDtos.ProductForm form) {
        Category category = categoryService.requireCategory(form.getCategoryId());
        Product product = Product.builder()
            .productName(form.getProductName().trim())
            .description(normalizeText(form.getDescription()))
            .price(form.getPrice())
            .seller(currentUser)
            .category(category)
            .status(StatusValues.PRODUCT_PENDING)
            .auditComment("等待管理员审核")
            .build();
        fillImage(product, form);
        Product saved = productRepository.save(product);
        productAuditLogService.record(saved, currentUser, "CREATE", null, saved.getStatus(), saved.getAuditComment());
        return toDetail(saved);
    }

    @Transactional
    public ProductDtos.ProductDetail updateProduct(Long productId, UserInfo currentUser, ProductDtos.ProductForm form) {
        Product product = requireProduct(productId);
        if (!canManageProduct(product, currentUser)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "没有权限修改该商品");
        }
        if (StatusValues.PRODUCT_SOLD.equals(product.getStatus()) && !isAdmin(currentUser)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "已售商品不能修改");
        }
        String previousStatus = product.getStatus();
        product.setProductName(form.getProductName().trim());
        product.setDescription(normalizeText(form.getDescription()));
        product.setPrice(form.getPrice());
        product.setCategory(categoryService.requireCategory(form.getCategoryId()));
        if (!isAdmin(currentUser)) {
            product.setStatus(StatusValues.PRODUCT_PENDING);
            product.setAuditComment("修改后等待重新审核");
        }
        fillImage(product, form);
        Product saved = productRepository.save(product);
        productAuditLogService.record(saved, currentUser, "UPDATE", previousStatus, saved.getStatus(), saved.getAuditComment());
        return toDetail(saved);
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
        return toDetail(product);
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
        return productRepository.search(StatusValues.PRODUCT_PENDING, null, null, null)
            .stream()
            .map(this::toCard)
            .toList();
    }

    public List<ProductDtos.ProductCard> adminProducts(String keyword,
                                                       Long categoryId,
                                                       String status,
                                                       String sortBy,
                                                       String sortDir) {
        String normalizedKeyword = StringUtils.hasText(keyword) ? keyword.trim() : null;
        String normalizedStatus = StringUtils.hasText(status) ? status.trim() : null;
        return sortProductCards(productRepository.search(normalizedStatus, categoryId, null, normalizedKeyword)
            .stream()
            .map(this::toCard)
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
        return toDetail(product);
    }

    public record ProductImagePayload(String imageType, byte[] content) {
    }

    private ProductDtos.ProductCard toCard(Product product) {
        Double rating = reviewRepository.averageSellerRating(product.getSeller().getUserId());
        return new ProductDtos.ProductCard(
            product.getProductId(),
            product.getProductName(),
            product.getDescription(),
            product.getPrice(),
            product.getStatus(),
            product.getCreateTime(),
            product.getAuditComment(),
            product.getCategory().getCategoryId(),
            product.getCategory().getCategoryName(),
            product.getSeller().getUserId(),
            product.getSeller().getUsername(),
            rating == null ? 0D : Math.round(rating * 10.0) / 10.0,
            product.getProductImage() != null && product.getProductImage().length > 0
        );
    }

    private ProductDtos.ProductDetail toDetail(Product product) {
        UserDtos.UserProfile seller = userService.toProfile(product.getSeller());
        return new ProductDtos.ProductDetail(
            product.getProductId(),
            product.getProductName(),
            product.getDescription(),
            product.getPrice(),
            product.getStatus(),
            product.getCreateTime(),
            product.getAuditComment(),
            new CategoryDtos.CategoryView(product.getCategory().getCategoryId(), product.getCategory().getCategoryName()),
            seller,
            product.getProductImage() != null && product.getProductImage().length > 0,
            productAuditLogService.listLogs(product.getProductId())
        );
    }

    private boolean canViewProduct(Product product, UserInfo currentUser) {
        if (StatusValues.PRODUCT_ON_SALE.equals(product.getStatus()) || StatusValues.PRODUCT_SOLD.equals(product.getStatus())) {
            return true;
        }
        return canManageProduct(product, currentUser) || isAdmin(currentUser);
    }

    private boolean canManageProduct(Product product, UserInfo currentUser) {
        return currentUser != null
            && (isAdmin(currentUser) || product.getSeller().getUserId().equals(currentUser.getUserId()));
    }

    private boolean isAdmin(UserInfo currentUser) {
        return currentUser != null && StatusValues.ROLE_ADMIN.equals(currentUser.getRole());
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

    private String normalizeText(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private List<ProductDtos.ProductCard> sortProductCards(List<ProductDtos.ProductCard> cards,
                                                           String sortBy,
                                                           String sortDir) {
        Comparator<ProductDtos.ProductCard> comparator = switch (normalizeSortKey(sortBy, "createTime")) {
            case "productName" -> Comparator.comparing(ProductDtos.ProductCard::productName, String.CASE_INSENSITIVE_ORDER);
            case "price" -> Comparator.comparing(ProductDtos.ProductCard::price);
            case "sellerName" -> Comparator.comparing(ProductDtos.ProductCard::sellerName, String.CASE_INSENSITIVE_ORDER);
            case "categoryName" -> Comparator.comparing(ProductDtos.ProductCard::categoryName, String.CASE_INSENSITIVE_ORDER);
            case "status" -> Comparator.comparing(ProductDtos.ProductCard::status, String.CASE_INSENSITIVE_ORDER);
            case "sellerRating" -> Comparator.comparing(ProductDtos.ProductCard::sellerRating);
            default -> Comparator.comparing(ProductDtos.ProductCard::createTime);
        };

        if (!isAscending(sortDir)) {
            comparator = comparator.reversed();
        }

        return cards.stream().sorted(comparator).toList();
    }

    private String normalizeSortKey(String sortBy, String defaultValue) {
        return StringUtils.hasText(sortBy) ? sortBy.trim() : defaultValue;
    }

    private boolean isAscending(String sortDir) {
        return "asc".equalsIgnoreCase(sortDir);
    }
}
