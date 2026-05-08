package com.campus.trade.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.ProductDtos;
import com.campus.trade.dto.UserDtos;
import com.campus.trade.model.Category;
import com.campus.trade.model.Product;
import com.campus.trade.model.UserInfo;
import java.time.LocalDateTime;
import com.campus.trade.repository.ChatConversationRepository;
import com.campus.trade.repository.ChatMessageRepository;
import com.campus.trade.repository.OrderItemRepository;
import com.campus.trade.repository.OrderStatusLogRepository;
import com.campus.trade.repository.ProductAuditLogRepository;
import com.campus.trade.repository.ProductRepository;
import com.campus.trade.repository.ReportRepository;
import com.campus.trade.repository.ReviewRepository;
import com.campus.trade.repository.TradeOrderRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CategoryService categoryService;

    @Mock
    private OrderItemRepository orderItemRepository;

    @Mock
    private TradeOrderRepository tradeOrderRepository;

    @Mock
    private OrderStatusLogRepository orderStatusLogRepository;

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private ReportRepository reportRepository;

    @Mock
    private ChatConversationRepository chatConversationRepository;

    @Mock
    private ChatMessageRepository chatMessageRepository;

    @Mock
    private ProductAuditLogRepository productAuditLogRepository;

    @Mock
    private SellerRatingService sellerRatingService;

    @Mock
    private UserService userService;

    @Mock
    private ProductAuditLogService productAuditLogService;

    @Mock
    private UserNotificationService userNotificationService;

    @Mock
    private OracleAnalyticsService oracleAnalyticsService;

    @InjectMocks
    private ProductService productService;

    @Test
    void getProductIncludesSellerReputationForFrontendDetail() {
        UserInfo seller = UserInfo.builder()
            .userId(7L)
            .username("seller_books")
            .role(StatusValues.ROLE_USER)
            .build();
        Category category = Category.builder()
            .categoryId(3L)
            .categoryName("Books")
            .build();
        Product product = Product.builder()
            .productId(21L)
            .productName("二手离散数学教材")
            .description("笔记完整，适合期末复习。")
            .price(new BigDecimal("35.00"))
            .seller(seller)
            .category(category)
            .listingType(StatusValues.PRODUCT_LISTING_SALE)
            .totalQuantity(5)
            .soldQuantity(2)
            .reservedQuantity(1)
            .status(StatusValues.PRODUCT_ON_SALE)
            .createTime(LocalDateTime.of(2026, 4, 10, 9, 30))
            .auditComment("审核通过，已上架。")
            .build();
        UserDtos.ReputationSummary reputation = new UserDtos.ReputationSummary(
            4.7,
            9L,
            4.8,
            4.6,
            4.7,
            8L,
            0.8889,
            0L,
            0.0,
            8L,
            7L,
            1L,
            0.875,
            0.125,
            6L,
            5L,
            1L,
            2L,
            3L,
            12L,
            9L,
            0.75,
            0L,
            0.0,
            1.0,
            86,
            "高信誉卖家",
            "high",
            "当前成交完成率、评价维度和纠纷控制都比较稳定，属于平台内更值得优先信任的一类卖家。",
            List.of("综合评分 4.7，累计 9 条评价。"),
            List.of(),
            true,
            "deepseek-chat"
        );
        UserDtos.UserProfile sellerProfile = new UserDtos.UserProfile(
            seller.getUserId(),
            seller.getUsername(),
            "seller_books@campus.local",
            "13800000000",
            StatusValues.ROLE_USER,
            LocalDateTime.of(2026, 3, 1, 8, 0),
            4.7,
            9L,
            reputation
        );

        when(productRepository.findByProductId(product.getProductId())).thenReturn(Optional.of(product));
        when(userService.toProfileWithAiInsight(seller)).thenReturn(sellerProfile);
        when(oracleAnalyticsService.productAvailableQuantity(product.getProductId())).thenReturn(2);
        when(productAuditLogService.listLogs(product.getProductId())).thenReturn(List.of());

        ProductDtos.ProductDetail detail = productService.getProduct(product.getProductId(), null);

        assertThat(detail.productId()).isEqualTo(21L);
        assertThat(detail.seller()).isNotNull();
        assertThat(detail.seller().reputation()).isNotNull();
        assertThat(detail.seller().reputation().profileLevel()).isEqualTo("高信誉卖家");
        assertThat(detail.seller().reputation().trustScore()).isEqualTo(86);
        assertThat(detail.seller().reputation().summaryText()).contains("值得优先信任");
        assertThat(detail.availableQuantity()).isEqualTo(2);
    }

    @Test
    void updateProductRejectsWantedListingWhenCommittedInventoryExists() {
        UserInfo seller = UserInfo.builder()
            .userId(7L)
            .username("seller")
            .role(StatusValues.ROLE_USER)
            .build();
        Category category = Category.builder()
            .categoryId(3L)
            .categoryName("Books")
            .build();
        Product product = Product.builder()
            .productId(15L)
            .productName("Original Product")
            .price(new BigDecimal("88.00"))
            .seller(seller)
            .category(category)
            .listingType(StatusValues.PRODUCT_LISTING_SALE)
            .totalQuantity(5)
            .soldQuantity(1)
            .reservedQuantity(1)
            .status(StatusValues.PRODUCT_ON_SALE)
            .build();
        ProductDtos.ProductForm form = new ProductDtos.ProductForm();
        form.setProductName("Updated Product");
        form.setPrice(new BigDecimal("99.00"));
        form.setCategoryId(category.getCategoryId());
        form.setListingType(StatusValues.PRODUCT_LISTING_WANTED);
        form.setSingleItem(Boolean.FALSE);
        form.setTotalQuantity(5);

        when(productRepository.findLockedByProductId(product.getProductId())).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> productService.updateProduct(product.getProductId(), seller, form))
            .isInstanceOf(ApiException.class)
            .satisfies(exception -> {
                ApiException apiException = (ApiException) exception;
                assertThat(apiException.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                assertThat(apiException.getMessage()).contains("发布类型");
            });
    }

    @Test
    void adminProductsCanFilterBySellerName() {
        UserInfo seller = UserInfo.builder()
            .userId(8L)
            .username("seller_alpha")
            .role(StatusValues.ROLE_USER)
            .build();
        Category category = Category.builder()
            .categoryId(5L)
            .categoryName("数码")
            .build();
        Product product = Product.builder()
            .productId(31L)
            .productName("二手显示器")
            .description("正常使用")
            .price(new BigDecimal("188.00"))
            .seller(seller)
            .category(category)
            .listingType(StatusValues.PRODUCT_LISTING_SALE)
            .totalQuantity(1)
            .soldQuantity(0)
            .reservedQuantity(0)
            .status(StatusValues.PRODUCT_ON_SALE)
            .createTime(LocalDateTime.of(2026, 4, 18, 9, 0))
            .build();

        when(productRepository.search(StatusValues.PRODUCT_ON_SALE, null, null, null, null)).thenReturn(List.of(product));
        when(sellerRatingService.summariesForSellers(List.of(seller.getUserId()))).thenReturn(
            java.util.Map.of(seller.getUserId(), SellerRatingService.SellerRatingSummary.empty())
        );

        List<ProductDtos.ProductCard> cards = productService.adminProducts("seller_alpha", null, StatusValues.PRODUCT_ON_SALE, "createTime", "desc");

        assertThat(cards).hasSize(1);
        assertThat(cards.get(0).sellerName()).isEqualTo("seller_alpha");
    }
}
