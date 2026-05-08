package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AdminDtos;
import com.campus.trade.dto.AiDtos;
import com.campus.trade.dto.DatabaseDtos;
import com.campus.trade.dto.NoticeDtos;
import com.campus.trade.dto.OrderDtos;
import com.campus.trade.dto.ProductDtos;
import com.campus.trade.dto.ReportDtos;
import com.campus.trade.dto.UserDtos;
import com.campus.trade.model.UserInfo;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class OracleInsightAssistantService {

    private static final int MAX_LIST_ITEMS = 6;
    private static final int FEATURE_OBJECT_LIMIT = 10;
    private static final int HOT_PRODUCT_LIMIT = 8;
    private static final int SLOW_PRODUCT_LIMIT = 8;
    private static final int CATEGORY_LIMIT = 6;

    private final StatsService statsService;
    private final ProductService productService;
    private final UserService userService;
    private final ReportService reportService;
    private final NoticeService noticeService;
    private final OrderService orderService;
    private final OracleAnalyticsService oracleAnalyticsService;
    private final OracleFeatureService oracleFeatureService;
    private final AiAgentAuditService aiAgentAuditService;
    private final DeepSeekChatService deepSeekChatService;
    private final ObjectMapper objectMapper;

    public AiDtos.OracleInsightAssistantResponse answer(UserInfo currentUser, AiDtos.OracleInsightAssistantRequest request) {
        ensureAdmin(currentUser);

        LocalDateTime generatedAt = LocalDateTime.now();
        OracleInsightContext context = buildContext(request, generatedAt);
        DeepSeekChatService.JsonCompletion<OracleInsightAssistantCompletionPayload> completion = deepSeekChatService.completeJson(
            "oracle-insight-assistant",
            buildSystemPrompt(),
            buildUserPrompt(context),
            OracleInsightAssistantCompletionPayload.class
        );
        OracleInsightAssistantCompletionPayload payload = completion.payload();

        return new AiDtos.OracleInsightAssistantResponse(
            buildDataScope(context),
            generatedAt,
            context.question(),
            fallbackText(payload.summary(), "本次 Oracle 检索已经拿到平台快照，当前更适合结合下方受控工具结果继续人工判断。"),
            fallbackText(payload.answer(), "建议先阅读本次调用到的受控工具与 Oracle 来源，再决定下一步进入商品、用户、订单或举报模块做人工处理。"),
            sanitizeList(payload.keyFindings()),
            sanitizeList(payload.actionSuggestions()),
            sanitizeList(payload.riskFlags()),
            context.toolSnapshots().stream().map(this::toToolCall).toList(),
            context.oracleSources(),
            true,
            normalizeConfidence(payload.confidence()),
            completion.model()
        );
    }

    private void ensureAdmin(UserInfo currentUser) {
        if (currentUser == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "请先登录后再使用 Oracle 检索助手");
        }
        if (!StatusValues.ROLE_ADMIN.equals(currentUser.getRole())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "仅管理员可以使用 Oracle 检索助手");
        }
    }

    private OracleInsightContext buildContext(AiDtos.OracleInsightAssistantRequest request, LocalDateTime generatedAt) {
        String question = normalizeQuestion(request == null ? null : request.getQuestion());
        String scope = normalizeScope(request == null ? null : request.getScope());
        LocalDateTime startTime = request == null ? null : request.getStartTime();
        LocalDateTime endTime = request == null ? null : request.getEndTime();

        LinkedHashSet<String> selectedTools = selectToolKeys(question, scope);
        List<PromptToolSnapshot> toolSnapshots = new ArrayList<>();
        for (String toolKey : selectedTools) {
            toolSnapshots.add(executeTool(toolKey, generatedAt, startTime, endTime));
        }

        return new OracleInsightContext(
            generatedAt,
            question,
            scope,
            startTime,
            endTime,
            toolSnapshots,
            mergeSources(toolSnapshots)
        );
    }

    private LinkedHashSet<String> selectToolKeys(String question, String scope) {
        LinkedHashSet<String> toolKeys = new LinkedHashSet<>();
        String normalizedQuestion = question.toLowerCase(Locale.ROOT);
        boolean broad = containsAny(normalizedQuestion, "oracle", "数据库", "总览", "概览", "整体", "总结", "答辩", "系统", "平台");
        boolean databaseQuestion = containsAny(normalizedQuestion,
            "表空间", "表", "主键", "外键", "索引", "视图", "物化视图", "序列", "触发器", "过程", "函数", "lob", "blob",
            "审计", "权限", "角色", "schema", "调度", "job", "字典");
        boolean productQuestion = containsAny(normalizedQuestion, "商品", "热销", "畅销", "库存", "积压", "销量", "分类", "卖得");
        boolean sellerQuestion = containsAny(normalizedQuestion, "卖家", "用户", "信誉", "画像", "信任", "账号", "交易额");
        boolean reportQuestion = containsAny(normalizedQuestion, "举报", "违规", "投诉", "审核", "风险");
        boolean orderQuestion = containsAny(normalizedQuestion, "订单", "支付", "取消", "发货", "退款", "履约", "完成");
        boolean noticeQuestion = containsAny(normalizedQuestion, "公告", "通知", "维护");
        boolean agentQuestion = containsAny(
            normalizedQuestion,
            "agent", "assistant", "ai", "llm", "deepseek", "model",
            "智能体", "助手", "助理", "模型", "大模型", "推理"
        );

        switch (scope) {
            case "DATABASE" -> {
                toolKeys.add("oracleFeatures");
                if (agentQuestion) {
                    toolKeys.add("agentRuns");
                }
            }
            case "MARKET" -> {
                toolKeys.add("dashboardMetrics");
                toolKeys.add("hotProducts");
                toolKeys.add("slowProducts");
                toolKeys.add("categorySales");
            }
            case "SELLER" -> {
                toolKeys.add("dashboardMetrics");
                toolKeys.add("sellerProfiles");
                toolKeys.add("tradeSnapshot");
            }
            case "RISK" -> {
                toolKeys.add("dashboardMetrics");
                toolKeys.add("riskReports");
                toolKeys.add("orderSnapshot");
            }
            case "ORDER" -> {
                toolKeys.add("dashboardMetrics");
                toolKeys.add("orderSnapshot");
            }
            case "NOTICE" -> toolKeys.add("activeNotices");
            case "AGENT" -> toolKeys.add("agentRuns");
            case "ALL" -> addAllTools(toolKeys);
            default -> {
                toolKeys.add("dashboardMetrics");
                if (databaseQuestion || broad) {
                    toolKeys.add("oracleFeatures");
                }
                if (productQuestion || broad) {
                    toolKeys.add("hotProducts");
                    toolKeys.add("slowProducts");
                    toolKeys.add("categorySales");
                }
                if (sellerQuestion || broad) {
                    toolKeys.add("sellerProfiles");
                    toolKeys.add("tradeSnapshot");
                }
                if (reportQuestion || broad) {
                    toolKeys.add("riskReports");
                }
                if (orderQuestion || broad) {
                    toolKeys.add("orderSnapshot");
                }
                if (noticeQuestion || broad) {
                    toolKeys.add("activeNotices");
                }
                if (agentQuestion || broad) {
                    toolKeys.add("agentRuns");
                }
            }
        }

        if (toolKeys.size() == 1 && toolKeys.contains("dashboardMetrics")) {
            toolKeys.add("hotProducts");
            toolKeys.add("riskReports");
        }
        return toolKeys;
    }

    private void addAllTools(LinkedHashSet<String> toolKeys) {
        toolKeys.add("dashboardMetrics");
        toolKeys.add("oracleFeatures");
        toolKeys.add("hotProducts");
        toolKeys.add("slowProducts");
        toolKeys.add("categorySales");
        toolKeys.add("sellerProfiles");
        toolKeys.add("tradeSnapshot");
        toolKeys.add("riskReports");
        toolKeys.add("orderSnapshot");
        toolKeys.add("activeNotices");
        toolKeys.add("agentRuns");
    }

    private PromptToolSnapshot executeTool(String toolKey,
                                           LocalDateTime generatedAt,
                                           LocalDateTime startTime,
                                           LocalDateTime endTime) {
        return switch (toolKey) {
            case "oracleFeatures" -> readOracleFeatures();
            case "dashboardMetrics" -> readDashboardMetrics();
            case "hotProducts" -> readHotProducts();
            case "slowProducts" -> readSlowProducts(generatedAt, startTime, endTime);
            case "categorySales" -> readCategorySales();
            case "sellerProfiles" -> readSellerProfiles(startTime, endTime);
            case "tradeSnapshot" -> readTradeSnapshot();
            case "riskReports" -> readRiskReports(startTime, endTime);
            case "orderSnapshot" -> readOrderSnapshot(startTime, endTime);
            case "activeNotices" -> readActiveNotices();
            case "agentRuns" -> readAgentRuns(startTime, endTime);
            default -> throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "未知的 Oracle 检索工具: " + toolKey);
        };
    }

    private PromptToolSnapshot readOracleFeatures() {
        DatabaseDtos.OracleFeatureStatus status = oracleFeatureService.oracleFeatureStatus();
        DatabaseDtos.OracleFeatureCounts counts = status.counts();
        OracleFeatureSnapshot snapshot = new OracleFeatureSnapshot(
            status.connectionUser().currentSchemaUser(),
            status.tablespaces().defaultTablespace(),
            status.tablespaces().indexTablespaces(),
            status.tablespaces().lobTablespaces(),
            counts.tableCount(),
            counts.primaryKeyCount(),
            counts.foreignKeyCount(),
            counts.indexCount(),
            counts.viewCount(),
            counts.materializedViewCount(),
            counts.sequenceCount(),
            counts.triggerCount(),
            counts.procedureCount(),
            counts.functionCount(),
            counts.lobCount(),
            counts.securityUserCount(),
            counts.securityRoleCount(),
            counts.auditLogCount(),
            limited(status.tables()),
            limited(status.views()),
            limited(status.schedulerSnapshot().materializedViews().stream().map(DatabaseDtos.MaterializedViewStatus::viewName).toList()),
            limited(status.sequences()),
            limited(status.triggers()),
            limited(status.procedures()),
            limited(status.functions()),
            limited(status.securityLayer().databaseUsers()),
            limited(status.securityLayer().roles())
        );

        long metadataObjectCount = counts.tableCount()
            + counts.viewCount()
            + counts.materializedViewCount()
            + counts.sequenceCount()
            + counts.triggerCount()
            + counts.procedureCount()
            + counts.functionCount();

        return new PromptToolSnapshot(
            "readOracleFeatureStatus",
            "读取 Oracle 结构元数据",
            "通过 Oracle 数据字典读取表、视图、序列、触发器、过程、函数、LOB、角色与审计信息",
            metadataObjectCount,
            List.of(
                "USER_TABLES",
                "USER_CONSTRAINTS",
                "USER_INDEXES",
                "USER_VIEWS",
                "USER_MVIEWS",
                "USER_SEQUENCES",
                "USER_TRIGGERS",
                "USER_OBJECTS",
                "USER_LOBS",
                "USER_SCHEDULER_JOBS",
                "ALL_USERS",
                "USER_TAB_PRIVS_MADE",
                "BUSINESS_AUDIT_LOG"
            ),
            buildSources(
                source("USER_TABLES", "DATA_DICTIONARY", "读取当前 Schema 下的数据表"),
                source("USER_CONSTRAINTS", "DATA_DICTIONARY", "读取主键与外键约束"),
                source("USER_INDEXES", "DATA_DICTIONARY", "读取索引元数据"),
                source("USER_VIEWS", "DATA_DICTIONARY", "读取普通视图"),
                source("USER_MVIEWS", "DATA_DICTIONARY", "读取物化视图状态"),
                source("USER_SEQUENCES", "DATA_DICTIONARY", "读取序列定义"),
                source("USER_TRIGGERS", "DATA_DICTIONARY", "读取触发器定义"),
                source("USER_OBJECTS", "DATA_DICTIONARY", "读取过程与函数对象"),
                source("USER_LOBS", "DATA_DICTIONARY", "读取 LOB 列与表空间"),
                source("USER_SCHEDULER_JOBS", "DATA_DICTIONARY", "读取调度任务状态"),
                source("ALL_USERS", "DATA_DICTIONARY", "读取数据库用户"),
                source("USER_TAB_PRIVS_MADE", "DATA_DICTIONARY", "读取最小权限授权"),
                source("BUSINESS_AUDIT_LOG", "TABLE", "读取业务审计日志")
            ),
            snapshot
        );
    }

    private PromptToolSnapshot readDashboardMetrics() {
        AdminDtos.DashboardView dashboard = statsService.dashboard();
        DashboardSnapshot snapshot = new DashboardSnapshot(
            dashboard.userCount(),
            dashboard.productCount(),
            dashboard.pendingProductCount(),
            dashboard.orderCount(),
            dashboard.pendingReportCount(),
            dashboard.totalTradeAmount()
        );
        return new PromptToolSnapshot(
            "readDashboardMetrics",
            "读取平台总览指标",
            "读取用户、商品、订单、举报和总交易额总览",
            1L,
            List.of("USER_INFO", "PRODUCT", "ORDERS", "REPORT"),
            buildSources(
                source("USER_INFO", "TABLE", "统计用户数量"),
                source("PRODUCT", "TABLE", "统计商品数量与待审数量"),
                source("ORDERS", "TABLE", "统计订单数量与交易额"),
                source("REPORT", "TABLE", "统计待处理举报数量")
            ),
            snapshot
        );
    }

    private PromptToolSnapshot readHotProducts() {
        List<HotProductSignal> signals = statsService.hotProducts().stream()
            .limit(HOT_PRODUCT_LIMIT)
            .map(item -> new HotProductSignal(item.id(), item.name(), quantity(item.count())))
            .toList();
        return new PromptToolSnapshot(
            "readHotProducts",
            "读取热销商品视图",
            "读取 HOT_PRODUCTS 视图中的商品销量排行",
            signals.size(),
            List.of("HOT_PRODUCTS", "ORDER_ITEM", "PRODUCT"),
            buildSources(
                source("HOT_PRODUCTS", "VIEW", "读取热销商品排行"),
                source("ORDER_ITEM", "TABLE", "销量明细来自订单项"),
                source("PRODUCT", "TABLE", "关联商品名称")
            ),
            signals
        );
    }

    private PromptToolSnapshot readSlowProducts(LocalDateTime generatedAt, LocalDateTime startTime, LocalDateTime endTime) {
        List<SlowProductSignal> signals = productService.adminProducts(
                null,
                null,
                StatusValues.PRODUCT_ON_SALE,
                "createTime",
                "desc",
                startTime,
                endTime
            ).stream()
            .filter(product -> StatusValues.PRODUCT_LISTING_SALE.equals(product.listingType()))
            .filter(product -> quantity(product.availableQuantity()) > 0)
            .map(product -> toSlowMovingSignal(product, generatedAt))
            .filter(signal -> signal.daysOnShelf() >= 3 || signal.soldQuantity() == 0 || signal.sellThroughPercent() <= 40)
            .sorted(Comparator
                .comparing(SlowProductSignal::soldQuantity)
                .thenComparing(SlowProductSignal::sellThroughPercent)
                .thenComparing(SlowProductSignal::daysOnShelf, Comparator.reverseOrder())
                .thenComparing(SlowProductSignal::availableQuantity, Comparator.reverseOrder()))
            .limit(SLOW_PRODUCT_LIMIT)
            .toList();

        return new PromptToolSnapshot(
            "readSlowProducts",
            "读取库存积压商品",
            "读取在售商品快照，识别上架时间较长或动销偏慢的商品",
            signals.size(),
            List.of("PRODUCT", "CATEGORY", "USER_INFO"),
            buildSources(
                source("PRODUCT", "TABLE", "读取在售商品、价格与库存字段"),
                source("CATEGORY", "TABLE", "读取商品分类"),
                source("USER_INFO", "TABLE", "读取卖家名称")
            ),
            signals
        );
    }

    private PromptToolSnapshot readCategorySales() {
        List<CategorySignal> signals = statsService.categorySales().stream()
            .limit(CATEGORY_LIMIT)
            .map(item -> new CategorySignal(item.id(), item.name(), quantity(item.count())))
            .toList();
        return new PromptToolSnapshot(
            "readCategorySales",
            "读取分类销量结构",
            "读取分类维度的销量排行，判断成交集中度",
            signals.size(),
            List.of("ORDER_ITEM", "PRODUCT", "CATEGORY"),
            buildSources(
                source("ORDER_ITEM", "TABLE", "读取订单项销量"),
                source("PRODUCT", "TABLE", "关联商品与分类"),
                source("CATEGORY", "TABLE", "读取分类名称")
            ),
            signals
        );
    }

    private PromptToolSnapshot readSellerProfiles(LocalDateTime startTime, LocalDateTime endTime) {
        List<UserDtos.UserProfile> profiles = userService.listUsers(
            null,
            StatusValues.ROLE_USER,
            "rating",
            "desc",
            startTime,
            endTime
        );

        List<UserDtos.UserProfile> sellerProfiles = profiles.stream()
            .filter(this::hasSellerSignals)
            .toList();

        List<SellerSignal> trustedSellers = sellerProfiles.stream()
            .filter(profile -> profile.reputation().trustScore() >= 68)
            .sorted(Comparator
                .comparingInt((UserDtos.UserProfile profile) -> profile.reputation().trustScore())
                .reversed()
                .thenComparing(profile -> safeLong(profile.ratingCount()), Comparator.reverseOrder()))
            .limit(MAX_LIST_ITEMS)
            .map(this::toSellerSignal)
            .toList();

        List<SellerSignal> riskSellers = sellerProfiles.stream()
            .filter(this::isRiskSeller)
            .sorted(Comparator
                .comparingDouble((UserDtos.UserProfile profile) -> safeDouble(profile.reputation().reportRate()))
                .reversed()
                .thenComparing(profile -> safeDouble(profile.reputation().cancellationRate()), Comparator.reverseOrder())
                .thenComparing(profile -> profile.reputation().trustScore()))
            .limit(MAX_LIST_ITEMS)
            .map(this::toSellerSignal)
            .toList();

        SellerProfileSnapshot snapshot = new SellerProfileSnapshot(
            sellerProfiles.size(),
            trustedSellers,
            riskSellers
        );

        return new PromptToolSnapshot(
            "readSellerProfiles",
            "读取卖家画像快照",
            "读取卖家信誉、评价、履约和举报信号，识别优质与风险卖家",
            sellerProfiles.size(),
            List.of("USER_INFO", "PRODUCT", "ORDERS", "ORDER_ITEM", "REVIEW", "REPORT"),
            buildSources(
                source("USER_INFO", "TABLE", "读取卖家账号信息"),
                source("PRODUCT", "TABLE", "读取卖家发布商品情况"),
                source("ORDERS", "TABLE", "读取卖家订单履约情况"),
                source("ORDER_ITEM", "TABLE", "读取卖家订单项"),
                source("REVIEW", "TABLE", "读取评价与评分"),
                source("REPORT", "TABLE", "读取举报成立情况")
            ),
            snapshot
        );
    }

    private PromptToolSnapshot readTradeSnapshot() {
        List<TradeSnapshotRow> preview = oracleAnalyticsService.tradeSnapshotPreview().stream()
            .limit(MAX_LIST_ITEMS)
            .map(row -> new TradeSnapshotRow(
                row.userId(),
                row.username(),
                row.totalTradeAmount(),
                row.buyerOrderCount(),
                row.completedOrderCount(),
                row.sellerOrderCount(),
                row.publishedProductCount()
            ))
            .toList();

        TradeSnapshotSummary snapshot = new TradeSnapshotSummary(
            oracleAnalyticsService.tradeSnapshotRowCount(),
            preview
        );

        return new PromptToolSnapshot(
            "readTradeSnapshot",
            "读取交易物化视图快照",
            "读取 MV_USER_TRADE_SNAPSHOT 物化视图中的交易额聚合结果",
            snapshot.totalRows(),
            List.of("MV_USER_TRADE_SNAPSHOT"),
            buildSources(
                source("MV_USER_TRADE_SNAPSHOT", "MATERIALIZED_VIEW", "读取用户交易聚合快照")
            ),
            snapshot
        );
    }

    private PromptToolSnapshot readRiskReports(LocalDateTime startTime, LocalDateTime endTime) {
        List<ReportDtos.ReportView> reports = reportService.listReports(
            null,
            null,
            "reportTime",
            "desc",
            startTime,
            endTime
        );

        Map<ReportedProductKey, Long> grouped = new LinkedHashMap<>();
        for (ReportDtos.ReportView report : reports) {
            ReportedProductKey key = new ReportedProductKey(report.productId(), report.productName(), report.sellerName());
            grouped.merge(key, 1L, Long::sum);
        }

        List<ReportedProductSignal> topReportedProducts = grouped.entrySet().stream()
            .sorted(Map.Entry.<ReportedProductKey, Long>comparingByValue().reversed())
            .limit(MAX_LIST_ITEMS)
            .map(entry -> new ReportedProductSignal(
                entry.getKey().productId(),
                entry.getKey().productName(),
                entry.getKey().sellerName(),
                entry.getValue()
            ))
            .toList();

        List<PendingReportSignal> recentPendingReports = reports.stream()
            .filter(report -> StatusValues.REPORT_PENDING.equals(report.status()))
            .limit(MAX_LIST_ITEMS)
            .map(report -> new PendingReportSignal(
                report.reportId(),
                report.productId(),
                report.productName(),
                report.reporterName(),
                report.sellerName(),
                report.reason(),
                report.reportTime()
            ))
            .toList();

        ReportSnapshot snapshot = new ReportSnapshot(
            reports.size(),
            reports.stream().filter(report -> StatusValues.REPORT_PENDING.equals(report.status())).count(),
            reports.stream().filter(report -> StatusValues.REPORT_RESOLVED.equals(report.status())).count(),
            reports.stream().filter(report -> StatusValues.REPORT_REJECTED.equals(report.status())).count(),
            topReportedProducts,
            recentPendingReports
        );

        return new PromptToolSnapshot(
            "readRiskReports",
            "读取举报风险快照",
            "读取举报记录，识别集中被举报商品与待处理风险",
            reports.size(),
            List.of("REPORT", "PRODUCT", "USER_INFO"),
            buildSources(
                source("REPORT", "TABLE", "读取举报原因与处理状态"),
                source("PRODUCT", "TABLE", "关联被举报商品"),
                source("USER_INFO", "TABLE", "关联举报人与卖家")
            ),
            snapshot
        );
    }

    private PromptToolSnapshot readOrderSnapshot(LocalDateTime startTime, LocalDateTime endTime) {
        List<OrderDtos.OrderView> orders = orderService.allOrders(
            null,
            null,
            "orderTime",
            "desc",
            startTime,
            endTime
        );

        List<RecentOrderSignal> recentOrders = orders.stream()
            .limit(MAX_LIST_ITEMS)
            .map(order -> new RecentOrderSignal(
                order.orderId(),
                order.buyerName(),
                order.orderStatus(),
                order.totalPrice(),
                order.orderTime(),
                order.items().stream().map(OrderDtos.OrderItemView::productName).limit(2).toList()
            ))
            .toList();

        OrderSnapshot snapshot = new OrderSnapshot(
            orders.size(),
            orders.stream().filter(order -> StatusValues.ORDER_PENDING.equals(order.orderStatus())).count(),
            orders.stream().filter(order -> StatusValues.ORDER_PAID.equals(order.orderStatus())).count(),
            orders.stream().filter(order -> StatusValues.ORDER_FINISHED.equals(order.orderStatus())).count(),
            orders.stream().filter(order -> StatusValues.ORDER_CANCELLED.equals(order.orderStatus())).count(),
            orders.stream().filter(OrderDtos.OrderView::hasPendingCancelRequest).count(),
            recentOrders
        );

        return new PromptToolSnapshot(
            "readOrderSnapshot",
            "读取订单流转快照",
            "读取订单、订单项与状态日志，判断支付、完成和取消压力",
            orders.size(),
            List.of("ORDERS", "ORDER_ITEM", "ORDER_STATUS_LOG", "PRODUCT", "USER_INFO"),
            buildSources(
                source("ORDERS", "TABLE", "读取订单状态与金额"),
                source("ORDER_ITEM", "TABLE", "读取订单商品明细"),
                source("ORDER_STATUS_LOG", "TABLE", "读取状态流转日志"),
                source("PRODUCT", "TABLE", "关联商品名称"),
                source("USER_INFO", "TABLE", "关联买家与卖家")
            ),
            snapshot
        );
    }

    private PromptToolSnapshot readAgentRuns(LocalDateTime startTime, LocalDateTime endTime) {
        AiAgentAuditService.AgentHealthSnapshot healthSnapshot = aiAgentAuditService.healthSnapshot(startTime, endTime);
        List<AgentRunSignal> runs = aiAgentAuditService.recentRuns(MAX_LIST_ITEMS, startTime, endTime).stream()
            .map(run -> new AgentRunSignal(
                run.auditId(),
                run.assistantName(),
                run.actionType(),
                textValue(run.requestPayload(), "runId"),
                textValue(run.requestPayload(), "requestedModel"),
                textValue(run.resultPayload(), "actualModel"),
                textValue(run.requestPayload(), "responseType"),
                integerValue(run.resultPayload(), "attempt"),
                longValue(run.resultPayload(), "durationMs"),
                textValue(run.resultPayload(), "finishReason"),
                textValue(run.resultPayload(), "errorMessage"),
                run.changedAt(),
                run.requestPayload(),
                run.resultPayload(),
                run.remark()
            ))
            .toList();

        AgentAuditHealthSnapshot snapshot = new AgentAuditHealthSnapshot(
            healthSnapshot.totalRuns(),
            healthSnapshot.successCount(),
            healthSnapshot.nonSuccessCount(),
            healthSnapshot.successRatePercent(),
            healthSnapshot.averageDurationMs(),
            healthSnapshot.maxDurationMs(),
            healthSnapshot.latestRunAt(),
            healthSnapshot.startTime(),
            healthSnapshot.endTime(),
            buildAgentHealthHighlights(healthSnapshot),
            healthSnapshot.assistants().stream()
                .map(summary -> new AgentAssistantHealthSignal(
                    summary.assistantName(),
                    summary.totalRuns(),
                    summary.successCount(),
                    summary.nonSuccessCount(),
                    summary.successRatePercent(),
                    summary.averageDurationMs(),
                    summary.maxDurationMs(),
                    summary.lastRunStatus(),
                    summary.lastRunAt(),
                    summary.lastRunId()
                ))
                .toList(),
            healthSnapshot.recentFailures().stream()
                .map(failure -> new AgentFailureSignal(
                    failure.runId(),
                    failure.assistantName(),
                    failure.runStatus(),
                    failure.errorMessage(),
                    failure.finishReason(),
                    failure.changedAt()
                ))
                .toList(),
            runs
        );

        return new PromptToolSnapshot(
            "readAgentRuns",
            "读取 AI Agent 运行审计",
            "读取写回 BUSINESS_AUDIT_LOG 的 AI agent 调用记录，用于判断最近哪些助手调用成功、失败或返回异常",
            healthSnapshot.totalRuns(),
            List.of("BUSINESS_AUDIT_LOG"),
            buildSources(
                source("BUSINESS_AUDIT_LOG", "TABLE", "读取 ENTITY_TYPE=AI_AGENT 的助手运行审计记录")
            ),
            snapshot
        );
    }

    private PromptToolSnapshot readActiveNotices() {
        List<NoticeSignal> notices = noticeService.activeNotices().stream()
            .limit(MAX_LIST_ITEMS)
            .map(notice -> new NoticeSignal(
                notice.noticeId(),
                notice.title(),
                notice.noticeType(),
                notice.pinned(),
                notice.createdTime()
            ))
            .toList();

        NoticeSnapshot snapshot = new NoticeSnapshot(notices.size(), notices);
        return new PromptToolSnapshot(
            "readActiveNotices",
            "读取生效公告",
            "读取当前平台正在生效的公告与维护通知",
            notices.size(),
            List.of("SYSTEM_NOTICE"),
            buildSources(
                source("SYSTEM_NOTICE", "TABLE", "读取生效公告与维护通知")
            ),
            snapshot
        );
    }

    private String buildSystemPrompt() {
        return """
            You are an Oracle retrieval assistant for campus marketplace admins.
            You are NOT connected directly to the database. You can only reason over controlled tool snapshots that were already read by the backend.
            Your job is to answer the admin's question, explain what the current Oracle-backed snapshots show, and keep all conclusions inside the provided evidence.
            Never invent SQL, hidden columns, extra database objects, future outcomes, or unverified business facts.
            Never suggest automatic execution of high-risk operations. All actionSuggestions must be human-reviewed follow-up suggestions only.
            Return JSON only, with no Markdown and no extra explanation.
            The JSON must contain exactly these fields:
            summary: string
            answer: string
            keyFindings: string[]
            actionSuggestions: string[]
            riskFlags: string[]
            confidence: one of high, medium, low
            Write all strings in Simplified Chinese.
            """;
    }

    private String buildUserPrompt(OracleInsightContext context) {
        try {
            return """
                请基于下面的受控工具快照回答管理员问题。
                规则：
                1. summary 用一句中文说明最重要的结论。
                2. answer 用 2-4 句中文直接回答问题，并点出这是基于当前 Oracle 快照。
                3. keyFindings 只写最值得展示的发现，避免空泛措辞。
                4. actionSuggestions 只能是管理员人工复核或跟进建议，不能包含自动封禁、自动下架、自动改状态。
                5. riskFlags 需要提醒样本时间范围、累计口径、快照局限或证据不足。
                6. 如果问题涉及表、视图、序列、触发器、过程、函数、LOB、权限、审计等数据库细节，要明确指出对应的 Oracle 元数据来源。
                7. 如果问题更偏业务分析，要把“使用了哪些受控工具”和“读取了哪些 Oracle 来源”体现在回答逻辑中。

                Oracle retrieval context JSON:
                %s
                """.formatted(toPromptJson(context));
        } catch (JsonProcessingException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "构建 Oracle 检索助手提示词失败");
        }
    }

    private String toPromptJson(Object value) throws JsonProcessingException {
        return objectMapper.copy()
            .findAndRegisterModules()
            .writeValueAsString(value);
    }

    private String buildDataScope(OracleInsightContext context) {
        StringBuilder builder = new StringBuilder("本次回答仅基于后端受控工具即时读取的 Oracle 快照与业务聚合结果生成，模型不会直接执行 SQL，也不会自动修改订单、商品、举报或账号状态。");
        if (context.startTime() != null || context.endTime() != null) {
            builder.append(" 时间范围：")
                .append(context.startTime() == null ? "不限" : context.startTime())
                .append(" 至 ")
                .append(context.endTime() == null ? "不限" : context.endTime())
                .append("。");
        }
        return builder.toString();
    }

    private AiDtos.OracleToolCall toToolCall(PromptToolSnapshot snapshot) {
        return new AiDtos.OracleToolCall(
            snapshot.toolName(),
            snapshot.displayName(),
            snapshot.purpose(),
            snapshot.rowCount(),
            snapshot.oracleObjects()
        );
    }

    private List<AiDtos.OracleSourceRef> mergeSources(List<PromptToolSnapshot> toolSnapshots) {
        LinkedHashMap<String, AiDtos.OracleSourceRef> merged = new LinkedHashMap<>();
        for (PromptToolSnapshot snapshot : toolSnapshots) {
            for (AiDtos.OracleSourceRef source : snapshot.oracleSources()) {
                merged.putIfAbsent(source.objectType() + ":" + source.objectName(), source);
            }
        }
        return List.copyOf(merged.values());
    }

    private List<AiDtos.OracleSourceRef> buildSources(AiDtos.OracleSourceRef... sources) {
        return List.of(sources);
    }

    private AiDtos.OracleSourceRef source(String objectName, String objectType, String usage) {
        return new AiDtos.OracleSourceRef(objectName, objectType, usage);
    }

    private SlowProductSignal toSlowMovingSignal(ProductDtos.ProductCard product, LocalDateTime generatedAt) {
        int totalQuantity = Math.max(quantity(product.totalQuantity()), 1);
        int soldQuantity = quantity(product.soldQuantity());
        int availableQuantity = quantity(product.availableQuantity());
        long daysOnShelf = product.createTime() == null ? 0 : Math.max(ChronoUnit.DAYS.between(product.createTime(), generatedAt), 0);
        int sellThroughPercent = (int) Math.round((soldQuantity * 100.0d) / totalQuantity);
        return new SlowProductSignal(
            product.productId(),
            product.productName(),
            product.categoryName(),
            product.price(),
            soldQuantity,
            availableQuantity,
            daysOnShelf,
            sellThroughPercent
        );
    }

    private SellerSignal toSellerSignal(UserDtos.UserProfile profile) {
        UserDtos.ReputationSummary reputation = profile.reputation();
        return new SellerSignal(
            profile.userId(),
            profile.username(),
            reputation.trustScore(),
            profile.rating(),
            safeLong(profile.ratingCount()),
            reputation.sellerOrderCount(),
            reputation.publishedProductCount(),
            reputation.approvedReportedProductCount(),
            safeDouble(reputation.reportRate()),
            safeDouble(reputation.cancellationRate())
        );
    }

    private boolean hasSellerSignals(UserDtos.UserProfile profile) {
        if (profile == null || profile.reputation() == null) {
            return false;
        }
        return profile.reputation().publishedProductCount() > 0
            || profile.reputation().sellerOrderCount() > 0
            || safeLong(profile.ratingCount()) > 0;
    }

    private boolean isRiskSeller(UserDtos.UserProfile profile) {
        if (profile == null || profile.reputation() == null) {
            return false;
        }
        UserDtos.ReputationSummary reputation = profile.reputation();
        return reputation.approvedReportedProductCount() > 0
            || safeDouble(reputation.reportRate()) >= 0.10d
            || safeDouble(reputation.cancellationRate()) >= 0.25d
            || (!"low".equalsIgnoreCase(reputation.evidenceLevel()) && reputation.trustScore() < 55);
    }

    private List<String> sanitizeList(List<String> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        return values.stream()
            .filter(StringUtils::hasText)
            .map(String::trim)
            .distinct()
            .limit(MAX_LIST_ITEMS)
            .toList();
    }

    private String fallbackText(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim() : fallback;
    }

    private String normalizeConfidence(String confidence) {
        if (!StringUtils.hasText(confidence)) {
            return "medium";
        }
        String normalized = confidence.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "high", "medium", "low" -> normalized;
            default -> "medium";
        };
    }

    private String normalizeQuestion(String question) {
        if (!StringUtils.hasText(question)) {
            return "请总结当前平台最值得管理员关注的 Oracle 业务信号和数据库结构亮点。";
        }
        return question.trim();
    }

    private String normalizeScope(String scope) {
        if (!StringUtils.hasText(scope)) {
            return "AUTO";
        }
        return scope.trim().toUpperCase(Locale.ROOT);
    }

    private boolean containsAny(String content, String... keywords) {
        for (String keyword : keywords) {
            if (content.contains(keyword.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private int quantity(Long value) {
        return value == null ? 0 : value.intValue();
    }

    private int quantity(Integer value) {
        return value == null ? 0 : value;
    }

    private List<String> limited(List<String> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        return values.stream().limit(FEATURE_OBJECT_LIMIT).toList();
    }

    private long safeLong(Long value) {
        return value == null ? 0L : value;
    }

    private double safeDouble(Double value) {
        return value == null ? 0.0d : value;
    }

    private List<String> buildAgentHealthHighlights(AiAgentAuditService.AgentHealthSnapshot healthSnapshot) {
        if (healthSnapshot.totalRuns() <= 0) {
            return List.of("当前受控样本中没有读取到 AI_AGENT 审计记录。");
        }

        List<String> highlights = new ArrayList<>();
        String averageDurationText = healthSnapshot.averageDurationMs() == null
            ? "暂无平均耗时"
            : "平均耗时 " + healthSnapshot.averageDurationMs() + "ms";
        highlights.add(
            "最近样本共 " + healthSnapshot.totalRuns()
                + " 次 AI 助手调用，成功 " + healthSnapshot.successCount()
                + " 次，非成功 " + healthSnapshot.nonSuccessCount()
                + " 次，成功率 " + healthSnapshot.successRatePercent()
                + "%，" + averageDurationText + "。"
        );

        if (healthSnapshot.latestRunAt() != null) {
            highlights.add("最近一条 AI_AGENT 审计记录时间为 " + healthSnapshot.latestRunAt() + "。");
        }

        if (healthSnapshot.assistants() != null && !healthSnapshot.assistants().isEmpty()) {
            AiAgentAuditService.AssistantHealthSignal topAssistant = healthSnapshot.assistants().get(0);
            highlights.add(
                topAssistant.assistantName()
                    + " 最近样本共 " + topAssistant.totalRuns()
                    + " 次，成功率 " + topAssistant.successRatePercent()
                    + "%，最近状态为 " + fallbackText(topAssistant.lastRunStatus(), "UNKNOWN") + "。"
            );
        }

        if (healthSnapshot.recentFailures() == null || healthSnapshot.recentFailures().isEmpty()) {
            highlights.add("最近样本中没有读取到失败或异常调用记录。");
        } else {
            AiAgentAuditService.AgentFailureSignal failure = healthSnapshot.recentFailures().get(0);
            String failureReason = fallbackText(failure.errorMessage(), fallbackText(failure.finishReason(), "未知原因"));
            highlights.add(
                "最近一次异常调用来自 " + failure.assistantName()
                    + "，状态为 " + failure.runStatus()
                    + "，原因线索为 " + failureReason + "。"
            );
        }
        return highlights;
    }

    private String textValue(JsonNode node, String fieldName) {
        JsonNode value = node == null ? null : node.get(fieldName);
        if (value == null || value.isNull()) {
            return null;
        }
        return value.asText();
    }

    private Integer integerValue(JsonNode node, String fieldName) {
        JsonNode value = node == null ? null : node.get(fieldName);
        if (value == null || value.isNull() || !value.canConvertToInt()) {
            return null;
        }
        return value.intValue();
    }

    private Long longValue(JsonNode node, String fieldName) {
        JsonNode value = node == null ? null : node.get(fieldName);
        if (value == null || value.isNull() || !value.canConvertToLong()) {
            return null;
        }
        return value.longValue();
    }

    private record OracleInsightContext(
        LocalDateTime generatedAt,
        String question,
        String scope,
        LocalDateTime startTime,
        LocalDateTime endTime,
        List<PromptToolSnapshot> toolSnapshots,
        List<AiDtos.OracleSourceRef> oracleSources
    ) {
    }

    private record PromptToolSnapshot(
        String toolName,
        String displayName,
        String purpose,
        long rowCount,
        List<String> oracleObjects,
        List<AiDtos.OracleSourceRef> oracleSources,
        Object snapshot
    ) {
    }

    private record OracleFeatureSnapshot(
        String currentSchemaUser,
        String defaultTablespace,
        List<String> indexTablespaces,
        List<String> lobTablespaces,
        int tableCount,
        int primaryKeyCount,
        int foreignKeyCount,
        int indexCount,
        int viewCount,
        int materializedViewCount,
        int sequenceCount,
        int triggerCount,
        int procedureCount,
        int functionCount,
        int lobCount,
        int securityUserCount,
        int securityRoleCount,
        long auditLogCount,
        List<String> tables,
        List<String> views,
        List<String> materializedViews,
        List<String> sequences,
        List<String> triggers,
        List<String> procedures,
        List<String> functions,
        List<String> databaseUsers,
        List<String> securityRoles
    ) {
    }

    private record DashboardSnapshot(
        long userCount,
        long productCount,
        long pendingProductCount,
        long orderCount,
        long pendingReportCount,
        BigDecimal totalTradeAmount
    ) {
    }

    private record HotProductSignal(
        Long productId,
        String productName,
        int salesCount
    ) {
    }

    private record SlowProductSignal(
        Long productId,
        String productName,
        String categoryName,
        BigDecimal price,
        int soldQuantity,
        int availableQuantity,
        long daysOnShelf,
        int sellThroughPercent
    ) {
    }

    private record CategorySignal(
        Long categoryId,
        String categoryName,
        int salesCount
    ) {
    }

    private record SellerProfileSnapshot(
        int analyzedSellerCount,
        List<SellerSignal> trustedSellers,
        List<SellerSignal> riskSellers
    ) {
    }

    private record SellerSignal(
        Long userId,
        String username,
        int trustScore,
        Double rating,
        long ratingCount,
        long sellerOrderCount,
        long publishedProductCount,
        long approvedReportedProductCount,
        double reportRate,
        double cancellationRate
    ) {
    }

    private record TradeSnapshotSummary(
        int totalRows,
        List<TradeSnapshotRow> preview
    ) {
    }

    private record TradeSnapshotRow(
        Long userId,
        String username,
        BigDecimal totalTradeAmount,
        Long buyerOrderCount,
        Long completedOrderCount,
        Long sellerOrderCount,
        Long publishedProductCount
    ) {
    }

    private record ReportSnapshot(
        long totalCount,
        long pendingCount,
        long resolvedCount,
        long rejectedCount,
        List<ReportedProductSignal> topReportedProducts,
        List<PendingReportSignal> recentPendingReports
    ) {
    }

    private record ReportedProductSignal(
        Long productId,
        String productName,
        String sellerName,
        long reportCount
    ) {
    }

    private record PendingReportSignal(
        Long reportId,
        Long productId,
        String productName,
        String reporterName,
        String sellerName,
        String reason,
        LocalDateTime reportTime
    ) {
    }

    private record ReportedProductKey(
        Long productId,
        String productName,
        String sellerName
    ) {
    }

    private record OrderSnapshot(
        long totalCount,
        long pendingCount,
        long paidCount,
        long finishedCount,
        long cancelledCount,
        long pendingCancelRequestCount,
        List<RecentOrderSignal> recentOrders
    ) {
    }

    private record RecentOrderSignal(
        Long orderId,
        String buyerName,
        String orderStatus,
        BigDecimal totalPrice,
        LocalDateTime orderTime,
        List<String> productNames
    ) {
    }

    private record NoticeSnapshot(
        long activeCount,
        List<NoticeSignal> notices
    ) {
    }

    private record NoticeSignal(
        Long noticeId,
        String title,
        String noticeType,
        boolean pinned,
        LocalDateTime createdTime
    ) {
    }

    private record AgentAuditHealthSnapshot(
        long totalRuns,
        long successCount,
        long nonSuccessCount,
        int successRatePercent,
        Long averageDurationMs,
        Long maxDurationMs,
        LocalDateTime latestRunAt,
        LocalDateTime startTime,
        LocalDateTime endTime,
        List<String> healthHighlights,
        List<AgentAssistantHealthSignal> assistants,
        List<AgentFailureSignal> recentFailures,
        List<AgentRunSignal> recentRuns
    ) {
    }

    private record AgentAssistantHealthSignal(
        String assistantName,
        long totalRuns,
        long successCount,
        long nonSuccessCount,
        int successRatePercent,
        Long averageDurationMs,
        Long maxDurationMs,
        String lastRunStatus,
        LocalDateTime lastRunAt,
        String lastRunId
    ) {
    }

    private record AgentFailureSignal(
        String runId,
        String assistantName,
        String runStatus,
        String errorMessage,
        String finishReason,
        LocalDateTime changedAt
    ) {
    }

    private record AgentRunSignal(
        long auditId,
        String assistantName,
        String actionType,
        String runId,
        String requestedModel,
        String actualModel,
        String responseType,
        Integer attempt,
        Long durationMs,
        String finishReason,
        String errorMessage,
        LocalDateTime changedAt,
        JsonNode requestPayload,
        JsonNode resultPayload,
        String remark
    ) {
    }
}
