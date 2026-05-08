package com.campus.trade.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AiDtos;
import com.campus.trade.model.Category;
import com.campus.trade.model.OrderItem;
import com.campus.trade.model.OrderStatusLog;
import com.campus.trade.model.Product;
import com.campus.trade.model.ProductAuditLog;
import com.campus.trade.model.Report;
import com.campus.trade.model.TradeOrder;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.OrderStatusLogRepository;
import com.campus.trade.repository.ProductAuditLogRepository;
import com.campus.trade.repository.ProductRepository;
import com.campus.trade.repository.ReportRepository;
import com.campus.trade.repository.TradeOrderRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SupportAiReplyComposerTest {

    @Mock
    private DeepSeekChatService deepSeekChatService;

    @Mock
    private TradeOrderRepository tradeOrderRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ReportRepository reportRepository;

    @Mock
    private OrderStatusLogRepository orderStatusLogRepository;

    @Mock
    private ProductAuditLogRepository productAuditLogRepository;

    private SupportAiReplyComposer supportAiReplyComposer;

    @BeforeEach
    void setUp() {
        supportAiReplyComposer = new SupportAiReplyComposer(
            deepSeekChatService,
            tradeOrderRepository,
            productRepository,
            reportRepository,
            orderStatusLogRepository,
            productAuditLogRepository,
            new ObjectMapper().findAndRegisterModules()
        );
    }

    @Test
    void composeReplyIncludesRetrievedBusinessFactsInPromptContext() {
        LocalDateTime now = LocalDateTime.now();
        UserInfo requester = UserInfo.builder()
            .userId(2L)
            .username("student")
            .role(StatusValues.ROLE_USER)
            .build();
        UserInfo seller = UserInfo.builder()
            .userId(3L)
            .username("seller")
            .role(StatusValues.ROLE_USER)
            .build();
        UserInfo admin = UserInfo.builder()
            .userId(1L)
            .username("admin")
            .role(StatusValues.ROLE_ADMIN)
            .build();
        Category category = Category.builder()
            .categoryId(8L)
            .categoryName("Books")
            .build();
        Product product = Product.builder()
            .productId(77L)
            .productName("高数教材")
            .description("九成新，适合大一课程")
            .price(new BigDecimal("36.00"))
            .totalQuantity(1)
            .soldQuantity(0)
            .reservedQuantity(0)
            .seller(seller)
            .category(category)
            .status(StatusValues.PRODUCT_PENDING)
            .listingType(StatusValues.PRODUCT_LISTING_SALE)
            .createTime(now.minusDays(2))
            .auditComment("等待管理员审核")
            .build();

        TradeOrder order = TradeOrder.builder()
            .orderId(123L)
            .buyer(requester)
            .orderTime(now.minusHours(5))
            .totalPrice(new BigDecimal("36.00"))
            .orderStatus(StatusValues.ORDER_PAID)
            .orderRemark("晚点面交")
            .build();
        OrderItem orderItem = OrderItem.builder()
            .itemId(900L)
            .order(order)
            .product(product)
            .quantity(1)
            .price(new BigDecimal("36.00"))
            .build();
        order.setItems(new LinkedHashSet<>(List.of(orderItem)));

        Report report = Report.builder()
            .reportId(55L)
            .reporter(requester)
            .product(product)
            .reason("怀疑商品信息不完整")
            .status(StatusValues.REPORT_PENDING)
            .reportTime(now.minusHours(2))
            .build();

        OrderStatusLog deliveredLog = OrderStatusLog.builder()
            .logId(1L)
            .order(order)
            .operator(seller)
            .actionType("SELLER_DELIVERED")
            .previousStatus(StatusValues.ORDER_PAID)
            .newStatus(StatusValues.ORDER_PAID)
            .noteText("卖家已确认交付")
            .createTime(now.minusHours(1))
            .build();
        ProductAuditLog auditLog = ProductAuditLog.builder()
            .logId(2L)
            .product(product)
            .operator(admin)
            .actionType("CREATE")
            .previousStatus(null)
            .newStatus(StatusValues.PRODUCT_PENDING)
            .commentText("等待管理员审核")
            .createTime(now.minusDays(2))
            .build();

        SupportAiReplyComposer.SupportConversationSnapshot snapshot =
            new SupportAiReplyComposer.SupportConversationSnapshot(
                12L,
                requester.getUserId(),
                requester.getUsername(),
                requester.getRole(),
                now.minusHours(6),
                now.minusMinutes(5),
                List.of(new SupportAiReplyComposer.SupportMessageSnapshot(
                    requester.getUsername(),
                    requester.getRole(),
                    now.minusMinutes(5),
                    "订单 123 已经支付了，商品 77 还在待审核，举报 55 现在处理到哪一步了？"
                ))
            );

        when(tradeOrderRepository.findByOrderId(123L)).thenReturn(Optional.of(order));
        when(productRepository.findByProductId(77L)).thenReturn(Optional.of(product));
        when(reportRepository.findByReportId(55L)).thenReturn(Optional.of(report));
        when(orderStatusLogRepository.findByOrderOrderIdInOrderByCreateTimeAscLogIdAsc(List.of(123L)))
            .thenReturn(List.of(deliveredLog));
        when(productAuditLogRepository.findByProductProductIdOrderByCreateTimeAscLogIdAsc(77L))
            .thenReturn(List.of(auditLog));
        when(deepSeekChatService.completeJson(
            eq("support-assistant"),
            anyString(),
            anyString(),
            eq(SupportAssistantCompletionPayload.class)
        )).thenReturn(new DeepSeekChatService.JsonCompletion<>(
            new SupportAssistantCompletionPayload(
                "订单、商品审核和举报进度咨询",
                "已查到订单 #123 当前为已支付，且卖家已记录交付；商品 #77 仍在待审核，举报 #55 也还在待处理。若你要优先核对其中一项，请告诉我你想先处理订单、审核还是举报。",
                List.of("如需核对支付争议，请补充支付截图"),
                List.of("涉及订单与举报进度，仍需人工继续跟进", "涉及订单与举报进度，仍需人工继续跟进"),
                Boolean.TRUE,
                "high"
            ),
            "deepseek-chat"
        ));

        ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);

        AiDtos.SupportAssistantResponse response = supportAiReplyComposer.composeReply(snapshot, "先说清当前状态，再告诉用户下一步");

        verify(deepSeekChatService).completeJson(
            eq("support-assistant"),
            anyString(),
            promptCaptor.capture(),
            eq(SupportAssistantCompletionPayload.class)
        );

        String prompt = promptCaptor.getValue();
        assertThat(prompt).contains("\"requesterId\":2");
        assertThat(prompt).contains("\"referencedOrderIds\":[123]");
        assertThat(prompt).contains("\"referencedProductIds\":[77]");
        assertThat(prompt).contains("\"referencedReportIds\":[55]");
        assertThat(prompt).contains("\"orderId\":123");
        assertThat(prompt).contains("\"productId\":77");
        assertThat(prompt).contains("\"reportId\":55");
        assertThat(prompt).contains("\"matchSource\":\"explicit_order_id\"");
        assertThat(prompt).contains("\"matchSource\":\"explicit_product_id\"");
        assertThat(prompt).contains("\"matchSource\":\"explicit_report_id\"");
        assertThat(prompt).contains("\"workflowHint\"");
        assertThat(response.issueSummary()).isEqualTo("订单、商品审核和举报进度咨询");
        assertThat(response.missingInformation()).containsExactly("如需核对支付争议，请补充支付截图");
        assertThat(response.riskFlags()).containsExactly("涉及订单与举报进度，仍需人工继续跟进");
        assertThat(response.needsHumanReview()).isTrue();
    }
}
