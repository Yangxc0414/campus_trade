package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AiDtos;
import com.campus.trade.dto.SupportDtos;
import com.campus.trade.model.OrderItem;
import com.campus.trade.model.OrderStatusLog;
import com.campus.trade.model.Product;
import com.campus.trade.model.ProductAuditLog;
import com.campus.trade.model.Report;
import com.campus.trade.model.SupportConversation;
import com.campus.trade.model.SupportMessage;
import com.campus.trade.model.TradeOrder;
import com.campus.trade.repository.OrderStatusLogRepository;
import com.campus.trade.repository.ProductAuditLogRepository;
import com.campus.trade.repository.ProductRepository;
import com.campus.trade.repository.ReportRepository;
import com.campus.trade.repository.TradeOrderRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class SupportAiReplyComposer {

    private static final int MAX_LIST_ITEMS = 5;
    private static final int MAX_CONTEXT_MESSAGES = 12;
    private static final int MAX_DIRECT_RECORDS = 3;
    private static final int MAX_RECENT_RECORDS = 2;
    private static final int MAX_TIMELINE_ITEMS = 4;
    private static final int MAX_TEXT_SNIPPET = 180;
    private static final Pattern ORDER_ID_PATTERN =
        Pattern.compile("(?i)(?:订单|order)(?:\\s*(?:id|号|编号))?[^0-9]{0,6}(\\d{1,12})");
    private static final Pattern PRODUCT_ID_PATTERN =
        Pattern.compile("(?i)(?:商品|宝贝|物品|product)(?:\\s*(?:id|号|编号))?[^0-9]{0,6}(\\d{1,12})");
    private static final Pattern REPORT_ID_PATTERN =
        Pattern.compile("(?i)(?:举报|投诉|report)(?:\\s*(?:id|单号|号|编号))?[^0-9]{0,6}(\\d{1,12})");
    private static final List<String> ORDER_KEYWORDS = List.of(
        "订单",
        "order",
        "买家",
        "卖家",
        "取消",
        "退款",
        "完成",
        "交付",
        "发货"
    );
    private static final List<String> PAYMENT_KEYWORDS = List.of(
        "支付",
        "付款",
        "扣款",
        "转账",
        "pay",
        "pending",
        "paid"
    );
    private static final List<String> PRODUCT_KEYWORDS = List.of(
        "商品",
        "宝贝",
        "物品",
        "上架",
        "下架",
        "审核",
        "驳回",
        "发布",
        "库存",
        "listing",
        "product"
    );
    private static final List<String> REPORT_KEYWORDS = List.of("举报", "投诉", "违规", "report");
    private static final List<String> ACCOUNT_KEYWORDS = List.of("账号", "账户", "登录", "密码", "封禁", "冻结", "认证", "安全");
    private static final List<String> REVIEW_KEYWORDS = List.of("评价", "评论", "差评", "review");
    private static final List<String> PAYMENT_PROOF_KEYWORDS = List.of("截图", "流水", "凭证", "支付凭证", "转账记录");
    private static final String FALLBACK_ISSUE_SUMMARY = "用户正在咨询客服问题";
    private static final String FALLBACK_REPLY =
        "你好，我已经收到你的问题。请补充更具体的信息，我会继续帮你处理。";

    private final DeepSeekChatService deepSeekChatService;
    private final TradeOrderRepository tradeOrderRepository;
    private final ProductRepository productRepository;
    private final ReportRepository reportRepository;
    private final OrderStatusLogRepository orderStatusLogRepository;
    private final ProductAuditLogRepository productAuditLogRepository;
    private final ObjectMapper objectMapper;

    public AiDtos.SupportAssistantResponse composeReply(SupportConversationSnapshot snapshot, String replyGoal) {
        SupportConversationPromptContext context = buildContext(snapshot, replyGoal);
        DeepSeekChatService.JsonCompletion<SupportAssistantCompletionPayload> completion = deepSeekChatService.completeJson(
            "support-assistant",
            buildSystemPrompt(),
            buildUserPrompt(context),
            SupportAssistantCompletionPayload.class
        );
        SupportAssistantCompletionPayload payload = completion.payload();

        return new AiDtos.SupportAssistantResponse(
            sanitizeIssueSummary(payload.issueSummary()),
            sanitizeReplyDraft(payload.replyDraft()),
            sanitizeList(payload.missingInformation()),
            sanitizeList(payload.riskFlags()),
            Boolean.TRUE.equals(payload.needsHumanReview()),
            normalizeConfidence(payload.confidence()),
            completion.model()
        );
    }

    public SupportConversationSnapshot fromConversationDetail(SupportDtos.ConversationDetail detail) {
        return new SupportConversationSnapshot(
            detail.conversation().conversationId(),
            detail.conversation().requesterId(),
            detail.conversation().requesterName(),
            detail.conversation().requesterRole(),
            detail.conversation().createTime(),
            detail.conversation().lastMessageTime(),
            detail.messages().stream()
                .map(message -> new SupportMessageSnapshot(
                    message.senderName(),
                    message.senderRole(),
                    message.createTime(),
                    message.messageText()
                ))
                .toList()
        );
    }

    public SupportConversationSnapshot fromConversation(SupportConversation conversation, List<SupportMessage> messages) {
        return new SupportConversationSnapshot(
            conversation.getConversationId(),
            conversation.getUser().getUserId(),
            conversation.getUser().getUsername(),
            conversation.getUser().getRole(),
            conversation.getCreateTime(),
            conversation.getLastMessageTime(),
            messages.stream()
                .map(message -> new SupportMessageSnapshot(
                    message.getSender().getUsername(),
                    message.getSender().getRole(),
                    message.getCreateTime(),
                    message.getMessageText()
                ))
                .toList()
        );
    }

    private SupportConversationPromptContext buildContext(SupportConversationSnapshot snapshot, String replyGoal) {
        List<SupportMessageSnapshot> allMessages = snapshot.messages() == null ? List.of() : snapshot.messages();
        List<SupportMessageContext> recentMessages = allMessages.stream()
            .skip(Math.max(allMessages.size() - MAX_CONTEXT_MESSAGES, 0))
            .map(message -> new SupportMessageContext(
                message.senderName(),
                message.senderRole(),
                message.createTime(),
                normalizeText(message.messageText())
            ))
            .toList();

        SupportIssueSignals issueSignals = analyzeIssueSignals(allMessages, replyGoal);
        RetrievedSupportFacts retrievedFacts = loadRetrievedFacts(snapshot, issueSignals);

        return new SupportConversationPromptContext(
            snapshot.conversationId(),
            snapshot.requesterId(),
            snapshot.requesterName(),
            snapshot.requesterRole(),
            snapshot.createTime(),
            snapshot.lastMessageTime(),
            normalizeText(replyGoal),
            recentMessages,
            issueSignals,
            retrievedFacts
        );
    }

    private SupportIssueSignals analyzeIssueSignals(List<SupportMessageSnapshot> messages, String replyGoal) {
        String combinedText = buildCombinedText(messages, replyGoal);
        List<String> issueCategories = new ArrayList<>();
        boolean touchesOrder = containsAnyKeyword(combinedText, ORDER_KEYWORDS);
        boolean touchesPayment = containsAnyKeyword(combinedText, PAYMENT_KEYWORDS);
        boolean touchesProduct = containsAnyKeyword(combinedText, PRODUCT_KEYWORDS);
        boolean touchesReport = containsAnyKeyword(combinedText, REPORT_KEYWORDS);
        boolean touchesAccount = containsAnyKeyword(combinedText, ACCOUNT_KEYWORDS);
        boolean touchesReview = containsAnyKeyword(combinedText, REVIEW_KEYWORDS);

        if (touchesOrder) {
            issueCategories.add("ORDER");
        }
        if (touchesPayment) {
            issueCategories.add("PAYMENT");
        }
        if (touchesProduct) {
            issueCategories.add("PRODUCT");
        }
        if (touchesReport) {
            issueCategories.add("REPORT");
        }
        if (touchesAccount) {
            issueCategories.add("ACCOUNT");
        }
        if (touchesReview) {
            issueCategories.add("REVIEW");
        }
        if (issueCategories.isEmpty()) {
            issueCategories.add("GENERAL");
        }

        List<Long> referencedOrderIds = extractIds(combinedText, ORDER_ID_PATTERN);
        List<Long> referencedProductIds = extractIds(combinedText, PRODUCT_ID_PATTERN);
        List<Long> referencedReportIds = extractIds(combinedText, REPORT_ID_PATTERN);

        List<String> suggestedMissingInformation = new ArrayList<>();
        if ((touchesOrder || touchesPayment) && referencedOrderIds.isEmpty()) {
            suggestedMissingInformation.add("订单号");
        }
        if (touchesPayment && !containsAnyKeyword(combinedText, PAYMENT_PROOF_KEYWORDS)) {
            suggestedMissingInformation.add("支付时间或支付截图");
        }
        if (touchesProduct && referencedProductIds.isEmpty()) {
            suggestedMissingInformation.add("商品编号");
        }
        if (touchesReport && referencedReportIds.isEmpty()) {
            suggestedMissingInformation.add("举报编号");
        }
        if (touchesAccount) {
            suggestedMissingInformation.add("异常提示文案和发生时间");
        }
        if (touchesReview) {
            suggestedMissingInformation.add("涉及的评价内容或订单号");
        }

        List<String> riskHints = new ArrayList<>();
        if (touchesOrder || touchesPayment) {
            riskHints.add("Order status, payment, and cancellation issues usually need workflow verification");
        }
        if (touchesProduct) {
            riskHints.add("Listing audit or inventory issues may require checking seller-side workflow");
        }
        if (touchesReport) {
            riskHints.add("Report handling is a manual admin workflow");
        }
        if (touchesAccount) {
            riskHints.add("Account and login issues must avoid promising direct account changes");
        }

        return new SupportIssueSignals(
            issueCategories,
            referencedOrderIds,
            referencedProductIds,
            referencedReportIds,
            sanitizeList(suggestedMissingInformation),
            sanitizeList(riskHints)
        );
    }

    private RetrievedSupportFacts loadRetrievedFacts(SupportConversationSnapshot snapshot, SupportIssueSignals issueSignals) {
        Long requesterId = snapshot.requesterId();
        List<SupportOrderFact> directOrders = loadDirectOrders(issueSignals.referencedOrderIds(), requesterId);
        List<SupportProductFact> directProducts = loadDirectProducts(issueSignals.referencedProductIds(), requesterId);
        List<SupportReportFact> directReports = loadDirectReports(issueSignals.referencedReportIds(), requesterId);

        List<SupportOrderFact> recentOrders = shouldLoadOrderHistory(issueSignals) && directOrders.isEmpty()
            ? loadRecentOrders(requesterId, directOrders)
            : List.of();
        List<SupportProductFact> recentProducts = shouldLoadProductHistory(issueSignals) && directProducts.isEmpty()
            ? loadRecentProducts(requesterId, directProducts)
            : List.of();
        List<SupportReportFact> recentReports = shouldLoadReportHistory(issueSignals) && directReports.isEmpty()
            ? loadRecentReports(requesterId, directReports)
            : List.of();

        return new RetrievedSupportFacts(
            directOrders,
            directProducts,
            directReports,
            recentOrders,
            recentProducts,
            recentReports
        );
    }

    private List<SupportOrderFact> loadDirectOrders(List<Long> orderIds, Long requesterId) {
        List<SupportOrderFact> facts = new ArrayList<>();
        for (Long orderId : orderIds) {
            if (facts.size() >= MAX_DIRECT_RECORDS) {
                break;
            }
            tradeOrderRepository.findByOrderId(orderId)
                .map(order -> toOrderFact(order, requesterId, "explicit_order_id"))
                .ifPresent(facts::add);
        }
        return facts;
    }

    private List<SupportProductFact> loadDirectProducts(List<Long> productIds, Long requesterId) {
        List<SupportProductFact> facts = new ArrayList<>();
        for (Long productId : productIds) {
            if (facts.size() >= MAX_DIRECT_RECORDS) {
                break;
            }
            productRepository.findByProductId(productId)
                .map(product -> toProductFact(product, requesterId, "explicit_product_id"))
                .ifPresent(facts::add);
        }
        return facts;
    }

    private List<SupportReportFact> loadDirectReports(List<Long> reportIds, Long requesterId) {
        List<SupportReportFact> facts = new ArrayList<>();
        for (Long reportId : reportIds) {
            if (facts.size() >= MAX_DIRECT_RECORDS) {
                break;
            }
            reportRepository.findByReportId(reportId)
                .map(report -> toReportFact(report, requesterId, "explicit_report_id"))
                .ifPresent(facts::add);
        }
        return facts;
    }

    private List<SupportOrderFact> loadRecentOrders(Long requesterId, List<SupportOrderFact> existingFacts) {
        if (requesterId == null) {
            return List.of();
        }
        LinkedHashSet<Long> seenOrderIds = new LinkedHashSet<>();
        existingFacts.stream().map(SupportOrderFact::orderId).forEach(seenOrderIds::add);

        List<SupportOrderFact> facts = new ArrayList<>();
        for (TradeOrder order : tradeOrderRepository.findBuyerOrders(requesterId)) {
            if (facts.size() >= MAX_RECENT_RECORDS) {
                break;
            }
            addRecentOrderFact(facts, seenOrderIds, order, requesterId, "recent_buyer_order");
        }
        if (facts.size() < MAX_RECENT_RECORDS) {
            for (TradeOrder order : tradeOrderRepository.findSellerOrders(requesterId)) {
                if (facts.size() >= MAX_RECENT_RECORDS) {
                    break;
                }
                addRecentOrderFact(facts, seenOrderIds, order, requesterId, "recent_seller_order");
            }
        }
        return facts;
    }

    private void addRecentOrderFact(List<SupportOrderFact> facts,
                                    LinkedHashSet<Long> seenOrderIds,
                                    TradeOrder order,
                                    Long requesterId,
                                    String matchSource) {
        if (order == null || order.getOrderId() == null || seenOrderIds.contains(order.getOrderId())) {
            return;
        }
        seenOrderIds.add(order.getOrderId());
        facts.add(toOrderFact(order, requesterId, matchSource));
    }

    private List<SupportProductFact> loadRecentProducts(Long requesterId, List<SupportProductFact> existingFacts) {
        if (requesterId == null) {
            return List.of();
        }
        LinkedHashSet<Long> seenProductIds = new LinkedHashSet<>();
        existingFacts.stream().map(SupportProductFact::productId).forEach(seenProductIds::add);

        List<SupportProductFact> facts = new ArrayList<>();
        for (Product product : productRepository.search(null, null, null, requesterId, null)) {
            if (facts.size() >= MAX_RECENT_RECORDS) {
                break;
            }
            if (product.getProductId() == null || seenProductIds.contains(product.getProductId())) {
                continue;
            }
            seenProductIds.add(product.getProductId());
            facts.add(toProductFact(product, requesterId, "recent_owned_product"));
        }
        return facts;
    }

    private List<SupportReportFact> loadRecentReports(Long requesterId, List<SupportReportFact> existingFacts) {
        if (requesterId == null) {
            return List.of();
        }
        LinkedHashSet<Long> seenReportIds = new LinkedHashSet<>();
        existingFacts.stream().map(SupportReportFact::reportId).forEach(seenReportIds::add);

        List<SupportReportFact> facts = new ArrayList<>();
        for (Report report : reportRepository.findTop5ByReporterUserIdOrderByReportTimeDesc(requesterId)) {
            if (facts.size() >= MAX_RECENT_RECORDS) {
                break;
            }
            addRecentReportFact(facts, seenReportIds, report, requesterId, "recent_reporter_record");
        }
        if (facts.size() < MAX_RECENT_RECORDS) {
            for (Report report : reportRepository.findTop5ByProductSellerUserIdOrderByReportTimeDesc(requesterId)) {
                if (facts.size() >= MAX_RECENT_RECORDS) {
                    break;
                }
                addRecentReportFact(facts, seenReportIds, report, requesterId, "recent_reported_product");
            }
        }
        return facts;
    }

    private void addRecentReportFact(List<SupportReportFact> facts,
                                     LinkedHashSet<Long> seenReportIds,
                                     Report report,
                                     Long requesterId,
                                     String matchSource) {
        if (report == null || report.getReportId() == null || seenReportIds.contains(report.getReportId())) {
            return;
        }
        seenReportIds.add(report.getReportId());
        facts.add(toReportFact(report, requesterId, matchSource));
    }

    private SupportOrderFact toOrderFact(TradeOrder order, Long requesterId, String matchSource) {
        List<OrderStatusLog> logs = orderStatusLogRepository.findByOrderOrderIdInOrderByCreateTimeAscLogIdAsc(List.of(order.getOrderId()));
        OrderFlowState flowState = resolveOrderFlowState(logs);
        String requesterRelation = resolveOrderRelation(order, requesterId);
        List<SupportOrderItemFact> items = order.getItems().stream()
            .sorted(Comparator.comparing(OrderItem::getItemId))
            .map(item -> new SupportOrderItemFact(
                item.getProduct().getProductId(),
                item.getProduct().getProductName(),
                item.getProduct().getStatus(),
                item.getQuantity(),
                item.getPrice(),
                item.getProduct().getSeller().getUserId(),
                item.getProduct().getSeller().getUsername()
            ))
            .toList();

        return new SupportOrderFact(
            order.getOrderId(),
            matchSource,
            requesterRelation,
            order.getOrderStatus(),
            order.getOrderTime(),
            order.getExpireTime(),
            order.getTotalPrice(),
            normalizeText(order.getOrderRemark()),
            order.getBuyer().getUserId(),
            order.getBuyer().getUsername(),
            items,
            flowState.pendingCancelRequest(),
            flowState.sellerMarkedDelivered(),
            deriveOrderWorkflowHint(order, requesterRelation, flowState),
            toStatusTimeline(logs)
        );
    }

    private SupportProductFact toProductFact(Product product, Long requesterId, String matchSource) {
        List<ProductAuditLog> logs = productAuditLogRepository.findByProductProductIdOrderByCreateTimeAscLogIdAsc(product.getProductId());
        boolean requesterOwnsProduct = requesterId != null && product.getSeller().getUserId().equals(requesterId);
        int totalQuantity = safeInt(product.getTotalQuantity());
        int soldQuantity = safeInt(product.getSoldQuantity());
        int reservedQuantity = safeInt(product.getReservedQuantity());

        return new SupportProductFact(
            product.getProductId(),
            matchSource,
            requesterOwnsProduct,
            product.getProductName(),
            product.getListingType(),
            product.getStatus(),
            product.getPrice(),
            totalQuantity,
            soldQuantity,
            reservedQuantity,
            Math.max(totalQuantity - soldQuantity - reservedQuantity, 0),
            product.getCreateTime(),
            product.getSeller().getUserId(),
            product.getSeller().getUsername(),
            product.getCategory().getCategoryName(),
            limitText(product.getDescription(), MAX_TEXT_SNIPPET),
            normalizeText(product.getAuditComment()),
            deriveProductWorkflowHint(product, requesterOwnsProduct),
            toAuditTimeline(logs)
        );
    }

    private SupportReportFact toReportFact(Report report, Long requesterId, String matchSource) {
        return new SupportReportFact(
            report.getReportId(),
            matchSource,
            resolveReportRelation(report, requesterId),
            report.getStatus(),
            report.getReportTime(),
            report.getProcessedTime(),
            report.getReporter().getUserId(),
            report.getReporter().getUsername(),
            report.getProduct().getProductId(),
            report.getProduct().getProductName(),
            report.getProduct().getStatus(),
            report.getProduct().getSeller().getUserId(),
            report.getProduct().getSeller().getUsername(),
            limitText(report.getReason(), MAX_TEXT_SNIPPET),
            normalizeText(report.getProcessedNote()),
            deriveReportWorkflowHint(report)
        );
    }

    private OrderFlowState resolveOrderFlowState(List<OrderStatusLog> logs) {
        boolean pendingCancelRequest = false;
        boolean sellerMarkedDelivered = false;
        for (OrderStatusLog log : logs) {
            if ("REQUEST_CANCEL".equals(log.getActionType())) {
                pendingCancelRequest = true;
            }
            if ("APPROVE_CANCEL".equals(log.getActionType()) || "REJECT_CANCEL".equals(log.getActionType())) {
                pendingCancelRequest = false;
            }
            if ("SELLER_DELIVERED".equals(log.getActionType())) {
                sellerMarkedDelivered = true;
            }
        }
        return new OrderFlowState(pendingCancelRequest, sellerMarkedDelivered);
    }

    private List<SupportTimelineEntry> toStatusTimeline(List<OrderStatusLog> logs) {
        return logs.stream()
            .skip(Math.max(logs.size() - MAX_TIMELINE_ITEMS, 0))
            .map(log -> new SupportTimelineEntry(
                log.getCreateTime(),
                log.getActionType(),
                log.getPreviousStatus(),
                log.getNewStatus(),
                normalizeText(log.getNoteText()),
                log.getOperator() == null ? null : log.getOperator().getUsername()
            ))
            .toList();
    }

    private List<SupportTimelineEntry> toAuditTimeline(List<ProductAuditLog> logs) {
        return logs.stream()
            .skip(Math.max(logs.size() - MAX_TIMELINE_ITEMS, 0))
            .map(log -> new SupportTimelineEntry(
                log.getCreateTime(),
                log.getActionType(),
                log.getPreviousStatus(),
                log.getNewStatus(),
                normalizeText(log.getCommentText()),
                log.getOperator() == null ? null : log.getOperator().getUsername()
            ))
            .toList();
    }

    private String deriveOrderWorkflowHint(TradeOrder order, String requesterRelation, OrderFlowState flowState) {
        if (StatusValues.ORDER_PENDING.equals(order.getOrderStatus())) {
            return "Pending orders can still be paid or cancelled before the expiry time.";
        }
        if (StatusValues.ORDER_PAID.equals(order.getOrderStatus())) {
            if (flowState.pendingCancelRequest()) {
                return "There is already a pending cancel request on this paid order and it needs seller or admin handling.";
            }
            if (flowState.sellerMarkedDelivered()) {
                return "The seller already marked delivery. The buyer side can confirm completion next.";
            }
            if ("SELLER".equals(requesterRelation)) {
                return "This paid order is waiting for the seller side to confirm delivery.";
            }
            return "This paid order is waiting for seller delivery confirmation before the buyer can complete it.";
        }
        if (StatusValues.ORDER_FINISHED.equals(order.getOrderStatus())) {
            return "This order has already been completed.";
        }
        if (StatusValues.ORDER_CANCELLED.equals(order.getOrderStatus())) {
            return "This order has already been cancelled.";
        }
        return null;
    }

    private String deriveProductWorkflowHint(Product product, boolean requesterOwnsProduct) {
        if (StatusValues.PRODUCT_PENDING.equals(product.getStatus())) {
            return "This listing is currently waiting for admin audit.";
        }
        if (StatusValues.PRODUCT_REJECTED.equals(product.getStatus())) {
            return requesterOwnsProduct
                ? "This listing was rejected. The seller can revise it and submit again."
                : "This listing was rejected in the audit workflow.";
        }
        if (StatusValues.PRODUCT_ON_SALE.equals(product.getStatus())) {
            return "This listing is currently live.";
        }
        if (StatusValues.PRODUCT_OFFLINE.equals(product.getStatus())) {
            return "This listing is currently offline.";
        }
        if (StatusValues.PRODUCT_SOLD.equals(product.getStatus())) {
            return "This listing is sold out or already completed.";
        }
        return null;
    }

    private String deriveReportWorkflowHint(Report report) {
        if (StatusValues.REPORT_PENDING.equals(report.getStatus())) {
            return "This report is still waiting for manual admin processing.";
        }
        if (StatusValues.REPORT_RESOLVED.equals(report.getStatus())) {
            return "This report has already been approved and processed.";
        }
        if (StatusValues.REPORT_REJECTED.equals(report.getStatus())) {
            return "This report has already been rejected.";
        }
        return null;
    }

    private boolean shouldLoadOrderHistory(SupportIssueSignals issueSignals) {
        return issueSignals.issueCategories().contains("ORDER") || issueSignals.issueCategories().contains("PAYMENT");
    }

    private boolean shouldLoadProductHistory(SupportIssueSignals issueSignals) {
        return issueSignals.issueCategories().contains("PRODUCT");
    }

    private boolean shouldLoadReportHistory(SupportIssueSignals issueSignals) {
        return issueSignals.issueCategories().contains("REPORT");
    }

    private String resolveOrderRelation(TradeOrder order, Long requesterId) {
        if (requesterId == null) {
            return "UNKNOWN";
        }
        if (order.getBuyer().getUserId().equals(requesterId)) {
            return "BUYER";
        }
        boolean sellerRelated = order.getItems().stream()
            .map(OrderItem::getProduct)
            .anyMatch(product -> product.getSeller().getUserId().equals(requesterId));
        return sellerRelated ? "SELLER" : "UNKNOWN";
    }

    private String resolveReportRelation(Report report, Long requesterId) {
        if (requesterId == null) {
            return "UNKNOWN";
        }
        if (report.getReporter().getUserId().equals(requesterId)) {
            return "REPORTER";
        }
        if (report.getProduct().getSeller().getUserId().equals(requesterId)) {
            return "REPORTED_SELLER";
        }
        return "UNKNOWN";
    }

    private List<Long> extractIds(String text, Pattern pattern) {
        if (!StringUtils.hasText(text)) {
            return List.of();
        }
        LinkedHashSet<Long> ids = new LinkedHashSet<>();
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            try {
                ids.add(Long.parseLong(matcher.group(1)));
            } catch (NumberFormatException ignored) {
                // Ignore malformed identifiers.
            }
            if (ids.size() >= MAX_DIRECT_RECORDS) {
                break;
            }
        }
        return List.copyOf(ids);
    }

    private String buildSystemPrompt() {
        return """
            You are an AI customer support assistant for a campus marketplace.
            You receive two evidence sources:
            1. the current support conversation
            2. retrieved business facts loaded from the database
            You may only rely on those facts.
            If a record is included through a recent_* matchSource, treat it as candidate context rather than a confirmed reference and ask the user to confirm the ID when needed.
            Never claim that you changed backend data, approved a refund, restored a listing, processed a report, changed an account, or completed a manual review unless the retrieved facts already show that final state.
            Never invent platform policies, penalties, compensation, time promises, or guarantees.
            Prefer replies that acknowledge the issue briefly, mention the verified current status when available, and tell the user the next concrete step.
            Return JSON only, with no Markdown and no extra explanation.
            The JSON must contain exactly these fields:
            issueSummary: string
            replyDraft: string
            missingInformation: string[]
            riskFlags: string[]
            needsHumanReview: boolean
            confidence: one of high, medium, low
            Write issueSummary, replyDraft, missingInformation, and riskFlags in Simplified Chinese.
            """;
    }

    private String buildUserPrompt(SupportConversationPromptContext context) {
        try {
            return """
                Please draft the next customer support reply using the structured context below.
                Rules:
                1. replyDraft must be a user-facing support chat reply in Simplified Chinese and should stay within about 220 Chinese characters.
                2. If the database facts confirm a current status, mention that status plainly.
                3. If only recent candidate records exist and no explicit ID match exists, ask the user to confirm the relevant ID before concluding.
                4. If key details are missing, ask for them directly in replyDraft and also list them in missingInformation.
                5. If the issue touches payment, order cancellation, report handling, listing audit disputes, account security, or another manual workflow, set needsHumanReview to true.
                6. Keep the tone calm, specific, and operational. Avoid generic filler or vague comfort language.
                7. If replyGoal is present, use it as a soft preference only and never violate the evidence.
                8. riskFlags should capture evidence gaps, ambiguous record matching, or manual-review risk.
                9. Never say you already checked something unless that fact appears in the retrieved context.

                Conversation and retrieved context JSON:
                %s
                """.formatted(objectMapper.writeValueAsString(context));
        } catch (JsonProcessingException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "构建客服助手提示词失败");
        }
    }

    private String sanitizeIssueSummary(String value) {
        String normalized = normalizeText(value);
        return StringUtils.hasText(normalized) ? truncate(normalized, 80) : FALLBACK_ISSUE_SUMMARY;
    }

    private String sanitizeReplyDraft(String value) {
        String normalized = normalizeText(value);
        return StringUtils.hasText(normalized) ? truncate(normalized, 240) : FALLBACK_REPLY;
    }

    private List<String> sanitizeList(List<String> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        return values.stream()
            .filter(StringUtils::hasText)
            .map(this::normalizeText)
            .distinct()
            .limit(MAX_LIST_ITEMS)
            .toList();
    }

    private String normalizeConfidence(String confidence) {
        if (!StringUtils.hasText(confidence)) {
            return "medium";
        }
        String normalized = confidence.trim().toLowerCase();
        return switch (normalized) {
            case "high", "medium", "low" -> normalized;
            default -> "medium";
        };
    }

    private String buildCombinedText(List<SupportMessageSnapshot> messages, String replyGoal) {
        StringBuilder builder = new StringBuilder();
        for (SupportMessageSnapshot message : messages) {
            if (!StringUtils.hasText(message.messageText())) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append('\n');
            }
            builder.append(message.messageText().trim());
        }
        if (StringUtils.hasText(replyGoal)) {
            if (builder.length() > 0) {
                builder.append('\n');
            }
            builder.append(replyGoal.trim());
        }
        return builder.toString();
    }

    private boolean containsAnyKeyword(String text, List<String> keywords) {
        if (!StringUtils.hasText(text)) {
            return false;
        }
        String normalizedText = text.toLowerCase();
        return keywords.stream().anyMatch(keyword -> normalizedText.contains(keyword.toLowerCase()));
    }

    private String normalizeText(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim().replaceAll("\\s+", " ");
    }

    private String limitText(String value, int maxLength) {
        String normalized = normalizeText(value);
        return StringUtils.hasText(normalized) ? truncate(normalized, maxLength) : null;
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    public record SupportConversationSnapshot(
        Long conversationId,
        Long requesterId,
        String requesterName,
        String requesterRole,
        LocalDateTime createTime,
        LocalDateTime lastMessageTime,
        List<SupportMessageSnapshot> messages
    ) {
    }

    public record SupportMessageSnapshot(
        String senderName,
        String senderRole,
        LocalDateTime createTime,
        String messageText
    ) {
    }

    private record SupportConversationPromptContext(
        Long conversationId,
        Long requesterId,
        String requesterName,
        String requesterRole,
        LocalDateTime createTime,
        LocalDateTime lastMessageTime,
        String replyGoal,
        List<SupportMessageContext> messages,
        SupportIssueSignals issueSignals,
        RetrievedSupportFacts retrievedFacts
    ) {
    }

    private record SupportMessageContext(
        String senderName,
        String senderRole,
        LocalDateTime createTime,
        String messageText
    ) {
    }

    private record SupportIssueSignals(
        List<String> issueCategories,
        List<Long> referencedOrderIds,
        List<Long> referencedProductIds,
        List<Long> referencedReportIds,
        List<String> suggestedMissingInformation,
        List<String> riskHints
    ) {
    }

    private record RetrievedSupportFacts(
        List<SupportOrderFact> directOrders,
        List<SupportProductFact> directProducts,
        List<SupportReportFact> directReports,
        List<SupportOrderFact> recentOrders,
        List<SupportProductFact> recentProducts,
        List<SupportReportFact> recentReports
    ) {
    }

    private record SupportOrderFact(
        Long orderId,
        String matchSource,
        String requesterRelation,
        String orderStatus,
        LocalDateTime orderTime,
        LocalDateTime expireTime,
        BigDecimal totalPrice,
        String orderRemark,
        Long buyerId,
        String buyerName,
        List<SupportOrderItemFact> items,
        boolean pendingCancelRequest,
        boolean sellerMarkedDelivered,
        String workflowHint,
        List<SupportTimelineEntry> recentTimeline
    ) {
    }

    private record SupportOrderItemFact(
        Long productId,
        String productName,
        String productStatus,
        Integer quantity,
        BigDecimal unitPrice,
        Long sellerId,
        String sellerName
    ) {
    }

    private record SupportProductFact(
        Long productId,
        String matchSource,
        boolean requesterOwnsProduct,
        String productName,
        String listingType,
        String status,
        BigDecimal price,
        int totalQuantity,
        int soldQuantity,
        int reservedQuantity,
        int availableQuantity,
        LocalDateTime createTime,
        Long sellerId,
        String sellerName,
        String categoryName,
        String description,
        String auditComment,
        String workflowHint,
        List<SupportTimelineEntry> recentTimeline
    ) {
    }

    private record SupportReportFact(
        Long reportId,
        String matchSource,
        String requesterRelation,
        String status,
        LocalDateTime reportTime,
        LocalDateTime processedTime,
        Long reporterId,
        String reporterName,
        Long productId,
        String productName,
        String productStatus,
        Long sellerId,
        String sellerName,
        String reason,
        String processedNote,
        String workflowHint
    ) {
    }

    private record SupportTimelineEntry(
        LocalDateTime createTime,
        String actionType,
        String previousStatus,
        String newStatus,
        String noteText,
        String operatorName
    ) {
    }

    private record OrderFlowState(boolean pendingCancelRequest, boolean sellerMarkedDelivered) {
    }
}
