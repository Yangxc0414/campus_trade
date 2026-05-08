package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.campus.trade.common.StatusValues;
import com.campus.trade.dto.AdminDtos;
import com.campus.trade.dto.AiDtos;
import com.campus.trade.dto.NoticeDtos;
import com.campus.trade.dto.ProductDtos;
import com.campus.trade.dto.ReportDtos;
import com.campus.trade.dto.SupportDtos;
import com.campus.trade.model.AgentDeskSession;
import com.campus.trade.model.UserInfo;
import com.campus.trade.repository.UserRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Slf4j
@RequiredArgsConstructor
public class AgentOrchestratorService {

    private static final int MAX_PENDING_ITEMS = 5;
    private static final int MAX_TASK_CARDS = 6;
    private static final int MAX_PROMPTS = 6;

    private final StatsService statsService;
    private final ProductService productService;
    private final ReportService reportService;
    private final SupportService supportService;
    private final NoticeService noticeService;
    private final UserRepository userRepository;
    private final AuditAssistantService auditAssistantService;
    private final ProductInsightAssistantService productInsightAssistantService;
    private final SellerInsightAssistantService sellerInsightAssistantService;
    private final OracleInsightAssistantService oracleInsightAssistantService;
    private final SupportAssistantService supportAssistantService;
    private final DeepSeekChatService deepSeekChatService;
    private final AgentDeskSessionService agentDeskSessionService;
    private final ObjectMapper objectMapper;

    @Transactional
    public AiDtos.AgentDeskChatResponse chat(UserInfo currentUser, AiDtos.AgentDeskChatRequest request) {
        ensureAdmin(currentUser);

        LocalDateTime generatedAt = LocalDateTime.now();
        String message = normalizeText(request == null ? null : request.getMessage());
        BacklogSnapshot backlog = loadBacklog(currentUser);
        RouteResolution route = resolveRoute(message, backlog);
        AgentDeskSession session = resolveSession(currentUser, request, route, message);
        if (session != null && StringUtils.hasText(message)) {
            agentDeskSessionService.appendUserMessage(session, currentUser, message, generatedAt);
        }

        AiDtos.AgentDeskChatResponse response = switch (route.intent()) {
            case "REPORT_AUDIT" -> buildReportAuditResponse(currentUser, generatedAt, route, backlog);
            case "PRODUCT_AUDIT" -> buildProductAuditResponse(currentUser, generatedAt, route, backlog);
            case "PRODUCT_INSIGHT" -> buildProductInsightResponse(currentUser, generatedAt, route, backlog);
            case "SELLER_INSIGHT" -> buildSellerInsightResponse(currentUser, generatedAt, route, backlog);
            case "ORACLE_INSIGHT" -> buildOracleInsightResponse(currentUser, generatedAt, route, backlog);
            case "SUPPORT_REPLY" -> buildSupportReplyResponse(currentUser, generatedAt, route, backlog);
            case "BACKLOG_SUMMARY", "UNKNOWN" -> buildBacklogResponse(generatedAt, backlog, route);
            default -> buildBacklogResponse(generatedAt, backlog, new RouteResolution("UNKNOWN", null, null, null, message, null));
        };
        AiDtos.AgentDeskChatResponse hydratedResponse = enrichResponse(response, session);
        if (session != null && StringUtils.hasText(message)) {
            agentDeskSessionService.appendAssistantMessage(session, hydratedResponse, generatedAt);
        }
        return hydratedResponse;
    }

    public List<AiDtos.AgentDeskSessionSummary> listSessions(UserInfo currentUser) {
        return agentDeskSessionService.listSessions(currentUser);
    }

    public AiDtos.AgentDeskSessionDetail sessionDetail(Long sessionId, UserInfo currentUser) {
        return agentDeskSessionService.sessionDetail(sessionId, currentUser);
    }

    @Transactional
    public AiDtos.AgentDeskMessageView appendSessionNote(Long sessionId,
                                                         UserInfo currentUser,
                                                         AiDtos.AgentDeskSessionNoteRequest request) {
        ensureAdmin(currentUser);
        String message = normalizeText(request == null ? null : request.getMessage());
        if (!StringUtils.hasText(message)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "执行记录内容不能为空");
        }
        return agentDeskSessionService.appendSystemNote(sessionId, currentUser, message);
    }

    private AiDtos.AgentDeskChatResponse buildBacklogResponse(LocalDateTime generatedAt,
                                                              BacklogSnapshot backlog,
                                                              RouteResolution route) {
        String reply = buildBacklogReply(backlog, "UNKNOWN".equals(route.intent()));
        return new AiDtos.AgentDeskChatResponse(
            null,
            null,
            route.intent(),
            reply,
            generatedAt,
            toBacklog(backlog),
            buildSuggestedPrompts(backlog),
            buildTaskCards(backlog),
            null,
            null,
            null,
            null,
            null,
            null
        );
    }

    private AiDtos.AgentDeskChatResponse buildReportAuditResponse(UserInfo currentUser,
                                                                  LocalDateTime generatedAt,
                                                                  RouteResolution route,
                                                                  BacklogSnapshot backlog) {
        Long reportId = route.targetId();
        if (reportId == null) {
            return buildBacklogResponse(generatedAt, backlog, new RouteResolution("UNKNOWN", null, null, null, route.focusQuestion(), null));
        }

        AiDtos.ReportAuditAssistantRequest request = new AiDtos.ReportAuditAssistantRequest();
        request.setReportId(reportId);
        request.setDecisionGoal(defaultText(route.focusQuestion(), "请给出可执行的举报处理建议，并说明是否可直接执行。"));
        AiDtos.AuditAssistantResponse auditSuggestion = auditAssistantService.suggestReportAudit(currentUser, request);
        AiDtos.AgentDeskAction action = auditSuggestion.canApplyDirectly()
            ? new AiDtos.AgentDeskAction(
                "APPLY_REPORT_AUDIT",
                "确认执行举报建议",
                auditSuggestion.targetId(),
                auditSuggestion.decisionId(),
                auditSuggestion.recommendedAction(),
                "/ai/audit-assistant/report/decisions/" + auditSuggestion.decisionId() + "/apply",
                true,
                auditSuggestion.suggestedNote()
            )
            : null;

        return new AiDtos.AgentDeskChatResponse(
            null,
            null,
            "REPORT_AUDIT",
            "我已调用举报审核 agent，并基于数据库里的举报与商品信息生成了一条处理建议。"
                + "当前建议已经写入 AI 审计日志，你可以先看原因、风险和备注，再决定是否执行。",
            generatedAt,
            toBacklog(backlog),
            buildSuggestedPrompts(backlog),
            buildTaskCards(backlog),
            auditSuggestion,
            null,
            null,
            null,
            null,
            action
        );
    }

    private AiDtos.AgentDeskChatResponse buildProductAuditResponse(UserInfo currentUser,
                                                                   LocalDateTime generatedAt,
                                                                   RouteResolution route,
                                                                   BacklogSnapshot backlog) {
        Long productId = route.targetId();
        if (productId == null) {
            return buildBacklogResponse(generatedAt, backlog, new RouteResolution("UNKNOWN", null, null, null, route.focusQuestion(), null));
        }

        AiDtos.ProductAuditAssistantRequest request = new AiDtos.ProductAuditAssistantRequest();
        request.setProductId(productId);
        request.setDecisionGoal(defaultText(route.focusQuestion(), "请给出可执行的商品审核建议，并说明是否可直接执行。"));
        AiDtos.AuditAssistantResponse auditSuggestion = auditAssistantService.suggestProductAudit(currentUser, request);
        AiDtos.AgentDeskAction action = auditSuggestion.canApplyDirectly()
            ? new AiDtos.AgentDeskAction(
                "APPLY_PRODUCT_AUDIT",
                "确认执行商品审核建议",
                auditSuggestion.targetId(),
                auditSuggestion.decisionId(),
                auditSuggestion.recommendedAction(),
                "/ai/audit-assistant/product/decisions/" + auditSuggestion.decisionId() + "/apply",
                true,
                auditSuggestion.suggestedNote()
            )
            : null;

        return new AiDtos.AgentDeskChatResponse(
            null,
            null,
            "PRODUCT_AUDIT",
            "我已调用商品审核 agent，并把这条商品的审核建议整理出来了。"
                + "如果你确认执行，后续会沿用现有审核链路更新业务表，并同步记录 AI 决策执行日志。",
            generatedAt,
            toBacklog(backlog),
            buildSuggestedPrompts(backlog),
            buildTaskCards(backlog),
            auditSuggestion,
            null,
            null,
            null,
            null,
            action
        );
    }

    private AiDtos.AgentDeskChatResponse buildProductInsightResponse(UserInfo currentUser,
                                                                     LocalDateTime generatedAt,
                                                                     RouteResolution route,
                                                                     BacklogSnapshot backlog) {
        AiDtos.ProductInsightAssistantRequest request = new AiDtos.ProductInsightAssistantRequest();
        request.setFocusQuestion(defaultText(route.focusQuestion(), "请总结当前平台商品与库存的优先关注点。"));
        AiDtos.ProductInsightAssistantResponse productInsight = productInsightAssistantService.generateSummary(currentUser, request);

        return new AiDtos.AgentDeskChatResponse(
            null,
            null,
            "PRODUCT_INSIGHT",
            "我已调用平台商品洞察 agent。先看下方总结、热销/滞销信号和建议动作，再决定要不要继续追某个具体商品或分类。",
            generatedAt,
            toBacklog(backlog),
            buildSuggestedPrompts(backlog),
            buildTaskCards(backlog),
            null,
            productInsight,
            null,
            null,
            null,
            null
        );
    }

    private AiDtos.AgentDeskChatResponse buildSellerInsightResponse(UserInfo currentUser,
                                                                    LocalDateTime generatedAt,
                                                                    RouteResolution route,
                                                                    BacklogSnapshot backlog) {
        AiDtos.SellerInsightAssistantRequest request = new AiDtos.SellerInsightAssistantRequest();
        request.setFocusQuestion(defaultText(route.focusQuestion(), "请总结当前卖家侧的信誉与风险分布。"));
        request.setRole(StatusValues.ROLE_USER);
        request.setSortBy("rating");
        request.setSortDir("desc");

        if (route.targetId() != null) {
            userRepository.findById(route.targetId()).ifPresent(user -> request.setKeyword(user.getUsername()));
        } else if (StringUtils.hasText(route.keyword())) {
            request.setKeyword(route.keyword());
        }

        AiDtos.SellerInsightAssistantResponse sellerInsight = sellerInsightAssistantService.generateSummary(currentUser, request);

        return new AiDtos.AgentDeskChatResponse(
            null,
            null,
            "SELLER_INSIGHT",
            "我已调用卖家画像 agent。结果更适合用来定位高信誉卖家、风险卖家和样本不足的人群，不会直接自动改角色或处罚。",
            generatedAt,
            toBacklog(backlog),
            buildSuggestedPrompts(backlog),
            buildTaskCards(backlog),
            null,
            null,
            sellerInsight,
            null,
            null,
            null
        );
    }

    private AiDtos.AgentDeskChatResponse buildOracleInsightResponse(UserInfo currentUser,
                                                                    LocalDateTime generatedAt,
                                                                    RouteResolution route,
                                                                    BacklogSnapshot backlog) {
        AiDtos.OracleInsightAssistantRequest request = new AiDtos.OracleInsightAssistantRequest();
        request.setQuestion(defaultText(route.focusQuestion(), "请帮我总结当前数据库、Oracle 特性和 AI agent 的整体运行情况。"));
        request.setScope(defaultText(route.scope(), "ALL"));
        AiDtos.OracleInsightAssistantResponse oracleInsight = oracleInsightAssistantService.answer(currentUser, request);

        return new AiDtos.AgentDeskChatResponse(
            null,
            null,
            "ORACLE_INSIGHT",
            "我已调用 Oracle / AI 联动检索 agent。下方结果会告诉你这次用了哪些受控工具、命中了哪些 Oracle 对象，以及当前最值得继续追的问题。",
            generatedAt,
            toBacklog(backlog),
            buildSuggestedPrompts(backlog),
            buildTaskCards(backlog),
            null,
            null,
            null,
            oracleInsight,
            null,
            null
        );
    }

    private AiDtos.AgentDeskChatResponse buildSupportReplyResponse(UserInfo currentUser,
                                                                   LocalDateTime generatedAt,
                                                                   RouteResolution route,
                                                                   BacklogSnapshot backlog) {
        Long conversationId = route.conversationId();
        if (conversationId == null) {
            return buildBacklogResponse(generatedAt, backlog, new RouteResolution("UNKNOWN", null, null, null, route.focusQuestion(), null));
        }

        AiDtos.SupportAssistantRequest request = new AiDtos.SupportAssistantRequest();
        request.setConversationId(conversationId);
        request.setReplyGoal(defaultText(route.focusQuestion(), "请基于当前会话生成一条适合管理员继续跟进的回复草稿。"));
        AiDtos.SupportAssistantResponse supportReply = supportAssistantService.generateReplyDraft(currentUser, request);

        return new AiDtos.AgentDeskChatResponse(
            null,
            null,
            "SUPPORT_REPLY",
            "我已调用客服回复 agent，并基于当前会话生成了一版回复草稿。你可以直接拿去人工润色，也可以回到客服页继续接管。",
            generatedAt,
            toBacklog(backlog),
            buildSuggestedPrompts(backlog),
            buildTaskCards(backlog),
            null,
            null,
            null,
            null,
            supportReply,
            null
        );
    }

    private BacklogSnapshot loadBacklog(UserInfo currentUser) {
        AdminDtos.DashboardView dashboard = statsService.dashboard();
        List<ProductDtos.ProductCard> pendingProducts = productService.adminProducts(
                null,
                null,
                StatusValues.PRODUCT_PENDING,
                "createTime",
                "desc"
            )
            .stream()
            .limit(MAX_PENDING_ITEMS)
            .toList();
        List<ReportDtos.ReportView> pendingReports = reportService.listReports(
                null,
                StatusValues.REPORT_PENDING,
                "reportTime",
                "desc"
            )
            .stream()
            .limit(MAX_PENDING_ITEMS)
            .toList();
        List<SupportDtos.ConversationSummary> supportQueue = supportService.listConversations(currentUser).stream()
            .filter(conversation -> conversation.unreadCount() > 0)
            .limit(MAX_PENDING_ITEMS)
            .toList();
        long supportUnreadCount = supportService.unreadCount(currentUser).unreadCount();
        List<NoticeDtos.NoticeView> activeNotices = noticeService.activeNotices().stream()
            .limit(MAX_PENDING_ITEMS)
            .toList();

        return new BacklogSnapshot(
            dashboard,
            pendingProducts,
            pendingReports,
            supportQueue,
            activeNotices,
            supportUnreadCount
        );
    }

    private RouteResolution resolveRoute(String message, BacklogSnapshot backlog) {
        if (!StringUtils.hasText(message)) {
            return new RouteResolution("BACKLOG_SUMMARY", null, null, null, null, null);
        }

        RouteResolution heuristic = heuristicRoute(message);
        if (!"UNKNOWN".equals(heuristic.intent())) {
            return applyDefaults(heuristic, backlog, message);
        }

        try {
            RouteResolution llmRoute = routeWithModel(message, backlog);
            if (llmRoute != null) {
                return applyDefaults(llmRoute, backlog, message);
            }
        } catch (RuntimeException exception) {
            log.warn("Agent desk router fallback triggered for message={}", message, exception);
        }

        return applyDefaults(heuristic, backlog, message);
    }

    private RouteResolution heuristicRoute(String message) {
        String normalized = message.trim().toLowerCase(Locale.ROOT);
        Long firstId = extractFirstLong(normalized);

        if (containsSupportReplyKeywords(normalized)) {
            return new RouteResolution("SUPPORT_REPLY", null, firstId, null, message, null);
        }
        if (containsReportAuditKeywords(normalized, firstId)) {
            return new RouteResolution("REPORT_AUDIT", firstId, null, null, message, null);
        }
        if (containsProductAuditKeywords(normalized, firstId)) {
            return new RouteResolution("PRODUCT_AUDIT", firstId, null, null, message, null);
        }
        if (containsSellerInsightKeywords(normalized)) {
            return new RouteResolution("SELLER_INSIGHT", firstId, null, null, message, null);
        }
        if (containsOracleInsightKeywords(normalized)) {
            return new RouteResolution("ORACLE_INSIGHT", null, null, null, message, inferOracleScope(normalized));
        }
        if (containsProductInsightKeywords(normalized)) {
            return new RouteResolution("PRODUCT_INSIGHT", null, null, null, message, null);
        }

        if (containsAny(normalized, "现在需要处理什么", "有什么要处理", "今天先处理什么", "待办", "优先处理", "今日重点")) {
            return new RouteResolution("BACKLOG_SUMMARY", null, null, null, message, null);
        }
        if (containsAny(normalized, "回复客服", "客服回复", "客服会话", "support")) {
            return new RouteResolution("SUPPORT_REPLY", null, firstId, null, message, null);
        }
        if (containsAny(normalized, "举报", "投诉", "report") && containsAny(normalized, "审", "处理", "看看", "分析")) {
            return new RouteResolution("REPORT_AUDIT", firstId, null, null, message, null);
        }
        if (containsAny(normalized, "商品") && containsAny(normalized, "审核", "审查", "过审", "驳回", "approve")) {
            return new RouteResolution("PRODUCT_AUDIT", firstId, null, null, message, null);
        }
        if (containsAny(normalized, "卖家", "信誉", "画像", "信任", "风险卖家")) {
            return new RouteResolution("SELLER_INSIGHT", firstId, null, null, message, null);
        }
        if (containsAny(normalized, "oracle", "数据库", "sql", "表", "视图", "索引", "agent日志", "ai日志", "deepseek")) {
            return new RouteResolution("ORACLE_INSIGHT", null, null, null, message, inferOracleScope(normalized));
        }
        if (containsAny(normalized, "平台", "热销", "滞销", "库存", "销量", "商品走势", "商品洞察", "市场")) {
            return new RouteResolution("PRODUCT_INSIGHT", null, null, null, message, null);
        }
        return new RouteResolution("UNKNOWN", null, null, null, message, null);
    }

    private RouteResolution routeWithModel(String message, BacklogSnapshot backlog) {
        DeepSeekChatService.JsonCompletion<RoutePayload> completion = deepSeekChatService.completeJson(
            "agent-desk-router",
            buildRoutingSystemPrompt(),
            buildRoutingUserPrompt(message, backlog),
            RoutePayload.class
        );
        RoutePayload payload = completion.payload();
        if (payload == null || !StringUtils.hasText(payload.intent())) {
            return null;
        }
        return new RouteResolution(
            payload.intent().trim().toUpperCase(Locale.ROOT),
            payload.targetId(),
            payload.conversationId(),
            normalizeText(payload.keyword()),
            normalizeText(payload.focusQuestion()),
            normalizeText(payload.scope())
        );
    }

    private RouteResolution applyDefaults(RouteResolution route, BacklogSnapshot backlog, String originalMessage) {
        String normalizedIntent = normalizeIntent(route.intent());
        Long targetId = route.targetId();
        Long conversationId = route.conversationId();
        String keyword = normalizeText(route.keyword());
        String focusQuestion = defaultText(route.focusQuestion(), normalizeText(originalMessage));
        String scope = normalizeText(route.scope());

        if ("REPORT_AUDIT".equals(normalizedIntent) && targetId == null && !backlog.pendingReports().isEmpty()) {
            targetId = backlog.pendingReports().get(0).reportId();
        }
        if ("PRODUCT_AUDIT".equals(normalizedIntent) && targetId == null && !backlog.pendingProducts().isEmpty()) {
            targetId = backlog.pendingProducts().get(0).productId();
        }
        if ("SUPPORT_REPLY".equals(normalizedIntent) && conversationId == null && !backlog.supportQueue().isEmpty()) {
            conversationId = backlog.supportQueue().get(0).conversationId();
        }
        if ("ORACLE_INSIGHT".equals(normalizedIntent) && !StringUtils.hasText(scope)) {
            scope = inferOracleScope(defaultText(focusQuestion, originalMessage));
        }

        return new RouteResolution(normalizedIntent, targetId, conversationId, keyword, focusQuestion, scope);
    }

    private String buildRoutingSystemPrompt() {
        return """
            You are the intent router for an admin agent desk in a campus marketplace system.
            Classify the admin's message into one supported intent and extract any useful target ids.
            Return JSON only, with no Markdown and no extra text.
            The JSON must contain exactly these fields:
            intent: one of BACKLOG_SUMMARY, REPORT_AUDIT, PRODUCT_AUDIT, PRODUCT_INSIGHT, SELLER_INSIGHT, ORACLE_INSIGHT, SUPPORT_REPLY, UNKNOWN
            targetId: number or null
            conversationId: number or null
            keyword: string or null
            focusQuestion: string or null
            scope: one of ALL, DATABASE, MARKET, SELLER, RISK, ORDER, NOTICE, AGENT, or null

            Routing rules:
            1. BACKLOG_SUMMARY means the user is asking what should be processed now or what the top pending work is.
            2. REPORT_AUDIT is for reviewing or processing a report / complaint / violation case.
            3. PRODUCT_AUDIT is for reviewing a pending product listing.
            4. PRODUCT_INSIGHT is for market, inventory, hot-selling, slow-moving, or product performance analysis.
            5. SELLER_INSIGHT is for seller portrait, trust, risk, or reputation analysis.
            6. ORACLE_INSIGHT is for database, Oracle object, AI log, or system-wide retrieval questions.
            7. SUPPORT_REPLY is for drafting a support reply based on a support conversation.
            8. If a numeric id is clearly tied to report/product/user/conversation, put it into targetId or conversationId.
            9. If the user asks about database plus AI agent status together, prefer ORACLE_INSIGHT with scope AGENT or ALL.
            10. Keep focusQuestion concise and write it in Simplified Chinese.
            """;
    }

    private String buildRoutingUserPrompt(String message, BacklogSnapshot backlog) {
        try {
            return """
                Admin message:
                %s

                Current backlog snapshot JSON:
                %s
                """.formatted(message, toPromptJson(new RoutingPromptSnapshot(toBacklog(backlog), buildTaskCards(backlog))));
        } catch (JsonProcessingException exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "构建 Agent Desk 路由提示词失败");
        }
    }

    private String toPromptJson(Object value) throws JsonProcessingException {
        return objectMapper.copy()
            .findAndRegisterModules()
            .writeValueAsString(value);
    }

    private AiDtos.AgentDeskBacklog toBacklog(BacklogSnapshot backlog) {
        List<String> highlights = new ArrayList<>();
        if (backlog.dashboard().pendingReportCount() > 0) {
            ReportDtos.ReportView first = backlog.pendingReports().isEmpty() ? null : backlog.pendingReports().get(0);
            highlights.add(first == null
                ? "当前仍有待处理举报。"
                : "待处理举报 " + backlog.dashboard().pendingReportCount() + " 条，最近一条是举报 #" + first.reportId() + "。");
        }
        if (backlog.dashboard().pendingProductCount() > 0) {
            ProductDtos.ProductCard first = backlog.pendingProducts().isEmpty() ? null : backlog.pendingProducts().get(0);
            highlights.add(first == null
                ? "当前仍有待审核商品。"
                : "待审核商品 " + backlog.dashboard().pendingProductCount() + " 个，最近一条是商品 #" + first.productId() + "。");
        }
        if (backlog.supportUnreadCount() > 0) {
            highlights.add("客服会话当前有 " + backlog.supportUnreadCount() + " 条未读消息。");
        }
        if (!backlog.activeNotices().isEmpty()) {
            highlights.add("当前有 " + backlog.activeNotices().size() + " 条有效公告在展示。");
        }

        return new AiDtos.AgentDeskBacklog(
            backlog.dashboard().pendingProductCount(),
            backlog.dashboard().pendingReportCount(),
            backlog.supportUnreadCount(),
            backlog.activeNotices().size(),
            backlog.dashboard().userCount(),
            backlog.dashboard().productCount(),
            highlights
        );
    }

    private List<AiDtos.AgentDeskTaskCard> buildTaskCards(BacklogSnapshot backlog) {
        return Stream.concat(
                Stream.concat(
                    backlog.pendingReports().stream().map(this::toReportTaskCard),
                    backlog.pendingProducts().stream().map(this::toProductTaskCard)
                ),
                Stream.concat(
                    backlog.supportQueue().stream().map(this::toSupportTaskCard),
                    backlog.activeNotices().stream().map(this::toNoticeTaskCard)
                )
            )
            .limit(MAX_TASK_CARDS)
            .toList();
    }

    private List<String> buildSuggestedPrompts(BacklogSnapshot backlog) {
        List<String> prompts = new ArrayList<>();
        prompts.add("现在需要处理什么");
        if (!backlog.pendingReports().isEmpty()) {
            prompts.add("帮我审核举报 " + backlog.pendingReports().get(0).reportId());
        }
        if (!backlog.pendingProducts().isEmpty()) {
            prompts.add("帮我审核商品 " + backlog.pendingProducts().get(0).productId());
        }
        if (!backlog.supportQueue().isEmpty()) {
            prompts.add("帮我回复客服会话 " + backlog.supportQueue().get(0).conversationId());
        }
        prompts.add("帮我做平台商品洞察");
        prompts.add("帮我查询数据库和 AI Agent 状态");
        return prompts.stream().distinct().limit(MAX_PROMPTS).toList();
    }

    private AiDtos.AgentDeskTaskCard toReportTaskCard(ReportDtos.ReportView report) {
        return new AiDtos.AgentDeskTaskCard(
            "REPORT_REVIEW",
            report.reportId(),
            "举报 #" + report.reportId() + " - " + defaultText(report.productName(), "未命名商品"),
            "举报人 " + defaultText(report.reporterName(), "未知用户") + "，原因：" + truncate(defaultText(report.reason(), "待核实"), 48),
            "/admin",
            report.status(),
            StatusValues.REPORT_PENDING.equals(report.status())
        );
    }

    private AiDtos.AgentDeskTaskCard toProductTaskCard(ProductDtos.ProductCard product) {
        return new AiDtos.AgentDeskTaskCard(
            "PRODUCT_REVIEW",
            product.productId(),
            "商品 #" + product.productId() + " - " + defaultText(product.productName(), "未命名商品"),
            "卖家 " + defaultText(product.sellerName(), "未知卖家") + "，价格 " + (product.price() == null ? "--" : product.price().stripTrailingZeros().toPlainString()),
            "/admin",
            product.status(),
            StatusValues.PRODUCT_PENDING.equals(product.status())
        );
    }

    private AiDtos.AgentDeskTaskCard toSupportTaskCard(SupportDtos.ConversationSummary conversation) {
        return new AiDtos.AgentDeskTaskCard(
            "SUPPORT_CONVERSATION",
            conversation.conversationId(),
            "客服会话 #" + conversation.conversationId() + " - " + defaultText(conversation.requesterName(), "未知用户"),
            truncate(defaultText(conversation.lastMessagePreview(), "等待查看会话内容"), 60),
            "/support",
            conversation.unreadCount() + " 条未读",
            conversation.unreadCount() > 0
        );
    }

    private AiDtos.AgentDeskTaskCard toNoticeTaskCard(NoticeDtos.NoticeView notice) {
        return new AiDtos.AgentDeskTaskCard(
            "ACTIVE_NOTICE",
            notice.noticeId(),
            "公告 #" + notice.noticeId() + " - " + defaultText(notice.title(), "未命名公告"),
            truncate(defaultText(notice.content(), "公告内容待查看"), 60),
            "/admin",
            notice.noticeStatus(),
            false
        );
    }

    private String buildBacklogReply(BacklogSnapshot backlog, boolean showCapabilityHint) {
        List<String> parts = new ArrayList<>();
        if (backlog.dashboard().pendingReportCount() > 0) {
            ReportDtos.ReportView firstReport = backlog.pendingReports().isEmpty() ? null : backlog.pendingReports().get(0);
            parts.add(firstReport == null
                ? "当前还有待处理举报。"
                : "当前最优先的一类任务是举报处理，共 " + backlog.dashboard().pendingReportCount() + " 条，最前面的是举报 #" + firstReport.reportId() + "。");
        }
        if (backlog.dashboard().pendingProductCount() > 0) {
            ProductDtos.ProductCard firstProduct = backlog.pendingProducts().isEmpty() ? null : backlog.pendingProducts().get(0);
            parts.add(firstProduct == null
                ? "同时还有待审核商品。"
                : "商品审核也有 " + backlog.dashboard().pendingProductCount() + " 个待处理，最近的是商品 #" + firstProduct.productId() + "。");
        }
        if (backlog.supportUnreadCount() > 0) {
            parts.add("客服侧还有 " + backlog.supportUnreadCount() + " 条未读消息，适合和审核任务并行跟进。");
        }
        if (parts.isEmpty()) {
            parts.add("当前待处理的审核与客服压力不高，可以转去看平台洞察、卖家画像或数据库健康情况。");
        }
        if (showCapabilityHint) {
            parts.add("你可以直接对我说“帮我审核举报 43”、“帮我审核商品 27”、“帮我做平台商品洞察”或“帮我查询数据库和 AI Agent 状态”。");
        }
        return String.join("", parts);
    }

    private void ensureAdmin(UserInfo currentUser) {
        if (currentUser == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "请先登录后再使用 Agent Desk");
        }
        if (!StatusValues.ROLE_ADMIN.equals(currentUser.getRole())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "仅管理员可以使用 Agent Desk");
        }
    }

    private AgentDeskSession resolveSession(UserInfo currentUser,
                                            AiDtos.AgentDeskChatRequest request,
                                            RouteResolution route,
                                            String message) {
        Long sessionId = request == null ? null : request.getSessionId();
        if (sessionId != null) {
            return agentDeskSessionService.requireSession(sessionId, currentUser);
        }
        if (!StringUtils.hasText(message)) {
            return null;
        }
        return agentDeskSessionService.createSession(currentUser, buildSessionTitle(route, message));
    }

    private AiDtos.AgentDeskChatResponse enrichResponse(AiDtos.AgentDeskChatResponse response, AgentDeskSession session) {
        if (response == null) {
            return null;
        }
        return new AiDtos.AgentDeskChatResponse(
            session == null ? null : session.getSessionId(),
            session == null ? null : session.getTitle(),
            response.intent(),
            response.reply(),
            response.generatedAt(),
            response.backlog(),
            response.suggestedPrompts(),
            response.taskCards(),
            response.auditSuggestion(),
            response.productInsight(),
            response.sellerInsight(),
            response.oracleInsight(),
            response.supportReply(),
            response.action()
        );
    }

    /*
    private String buildSessionTitle(RouteResolution route, String message) {
        return switch (normalizeIntent(route.intent())) {
            case "REPORT_AUDIT" -> route.targetId() == null ? "举报审核" : "举报审核 #" + route.targetId();
            case "PRODUCT_AUDIT" -> route.targetId() == null ? "商品审核" : "商品审核 #" + route.targetId();
            case "SUPPORT_REPLY" -> route.conversationId() == null ? "客服跟进" : "客服会话 #" + route.conversationId();
            case "PRODUCT_INSIGHT" -> "商品洞察";
            case "SELLER_INSIGHT" -> "卖家洞察";
            case "ORACLE_INSIGHT" -> "Oracle / Agent 分析";
            case "BACKLOG_SUMMARY" -> "待办巡检";
            default -> truncate(defaultText(message, "新会话"), 32);
        };
    }

    }
    */

    private String buildSessionTitle(RouteResolution route, String message) {
        return switch (normalizeIntent(route.intent())) {
            case "REPORT_AUDIT" -> route.targetId() == null ? "举报审核" : "举报审核 #" + route.targetId();
            case "PRODUCT_AUDIT" -> route.targetId() == null ? "商品审核" : "商品审核 #" + route.targetId();
            case "SUPPORT_REPLY" -> route.conversationId() == null ? "客服跟进" : "客服会话 #" + route.conversationId();
            case "PRODUCT_INSIGHT" -> "商品洞察";
            case "SELLER_INSIGHT" -> "卖家洞察";
            case "ORACLE_INSIGHT" -> "Oracle / Agent 分析";
            case "BACKLOG_SUMMARY" -> "待办巡检";
            default -> truncate(defaultText(message, "新会话"), 32);
        };
    }

    private String normalizeIntent(String value) {
        if (!StringUtils.hasText(value)) {
            return "UNKNOWN";
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "BACKLOG_SUMMARY", "REPORT_AUDIT", "PRODUCT_AUDIT", "PRODUCT_INSIGHT",
                "SELLER_INSIGHT", "ORACLE_INSIGHT", "SUPPORT_REPLY", "UNKNOWN" -> normalized;
            default -> "UNKNOWN";
        };
    }

    private String inferOracleScope(String question) {
        String normalized = defaultText(question, "").toLowerCase(Locale.ROOT);
        if (containsAny(normalized, "agent", "ai", "deepseek", "日志", "审计")) {
            return "AGENT";
        }
        if (containsAny(normalized, "表", "索引", "视图", "schema", "数据库", "oracle")) {
            return "DATABASE";
        }
        if (containsAny(normalized, "卖家", "用户", "信誉")) {
            return "SELLER";
        }
        if (containsAny(normalized, "举报", "风险", "违规")) {
            return "RISK";
        }
        if (containsAny(normalized, "订单", "支付")) {
            return "ORDER";
        }
        if (containsAny(normalized, "公告", "通知")) {
            return "NOTICE";
        }
        if (containsAny(normalized, "热销", "库存", "商品", "销量")) {
            return "MARKET";
        }
        return "ALL";
    }

    private boolean containsSupportReplyKeywords(String value) {
        return containsAny(value, "support", "\u5ba2\u670d", "\u5de5\u5355", "\u4f1a\u8bdd")
            && containsAny(value, "support", "\u5ba2\u670d", "\u4f1a\u8bdd", "\u56de\u590d", "\u8349\u7a3f", "\u8ddf\u8fdb", "\u63a5\u7ba1");
    }

    private boolean containsReportAuditKeywords(String value, Long firstId) {
        return containsAny(value, "report", "\u4e3e\u62a5", "\u6295\u8bc9", "\u8fdd\u89c4", "\u98ce\u9669")
            && (firstId != null
            || containsAny(value, "audit", "review", "\u5904\u7406", "\u5ba1\u6838", "\u770b\u770b", "\u5206\u6790", "\u6838\u5bf9", "\u8ddf\u8fdb"));
    }

    private boolean containsProductAuditKeywords(String value, Long firstId) {
        return containsAny(value, "product", "\u5546\u54c1", "\u4e0a\u67b6", "\u53d1\u5e03")
            && (firstId != null
            || containsAny(value, "audit", "review", "approve", "\u5ba1\u6838", "\u5ba1\u67e5", "\u8fc7\u5ba1", "\u9a73\u56de", "\u590d\u6838", "\u6838\u5bf9"));
    }

    private boolean containsSellerInsightKeywords(String value) {
        return containsAny(
            value,
            "seller",
            "\u5356\u5bb6",
            "\u753b\u50cf",
            "\u4fe1\u8a89",
            "\u4fe1\u7528",
            "\u58f0\u8a89",
            "\u4fe1\u4efb",
            "\u98ce\u9669\u5356\u5bb6"
        );
    }

    private boolean containsOracleInsightKeywords(String value) {
        return containsAny(
            value,
            "oracle",
            "sql",
            "deepseek",
            "\u6570\u636e\u5e93",
            "\u8868",
            "\u89c6\u56fe",
            "\u7d22\u5f15",
            "\u5ba1\u8ba1\u65e5\u5fd7",
            "\u8fd0\u884c\u65e5\u5fd7",
            "agent\u65e5\u5fd7",
            "ai\u65e5\u5fd7"
        );
    }

    private boolean containsProductInsightKeywords(String value) {
        return containsAny(
            value,
            "market",
            "inventory",
            "\u5e73\u53f0",
            "\u70ed\u9500",
            "\u6ede\u9500",
            "\u5e93\u5b58",
            "\u9500\u91cf",
            "\u5546\u54c1\u8d70\u52bf",
            "\u5546\u54c1\u6d1e\u5bdf",
            "\u5e02\u573a",
            "\u9009\u54c1",
            "\u7c7b\u76ee"
        );
    }

    private boolean containsAny(String value, String... keywords) {
        for (String keyword : keywords) {
            if (value.contains(keyword.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private Long extractFirstLong(String value) {
        StringBuilder digits = new StringBuilder();
        for (int index = 0; index < value.length(); index += 1) {
            char current = value.charAt(index);
            if (Character.isDigit(current)) {
                digits.append(current);
                continue;
            }
            if (!digits.isEmpty()) {
                break;
            }
        }
        if (digits.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(digits.toString());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private String normalizeText(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String defaultText(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim() : fallback;
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength) + "...";
    }

    private record BacklogSnapshot(
        AdminDtos.DashboardView dashboard,
        List<ProductDtos.ProductCard> pendingProducts,
        List<ReportDtos.ReportView> pendingReports,
        List<SupportDtos.ConversationSummary> supportQueue,
        List<NoticeDtos.NoticeView> activeNotices,
        long supportUnreadCount
    ) {
    }

    private record RouteResolution(
        String intent,
        Long targetId,
        Long conversationId,
        String keyword,
        String focusQuestion,
        String scope
    ) {
    }

    private record RoutePayload(
        String intent,
        Long targetId,
        Long conversationId,
        String keyword,
        String focusQuestion,
        String scope
    ) {
    }

    private record RoutingPromptSnapshot(
        AiDtos.AgentDeskBacklog backlog,
        List<AiDtos.AgentDeskTaskCard> taskCards
    ) {
    }
}
