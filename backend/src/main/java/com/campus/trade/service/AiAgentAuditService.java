package com.campus.trade.service;

import com.campus.trade.common.ApiException;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AiAgentAuditService {

    private static final String AGENT_ENTITY_TYPE = "AI_AGENT";
    private static final String AGENT_MODULE_NAME = "AI_AGENT";
    private static final String DECISION_ENTITY_TYPE = "AI_AGENT_DECISION";
    private static final String DECISION_MODULE_NAME = "AI_AGENT_DECISION";
    private static final String DEFAULT_AUDIT_ACTION_TYPE = "INSERT";
    private static final String ACTION_PROPOSAL_CREATED = "PROPOSAL_CREATED";
    private static final String ACTION_DECISION_EXECUTED = "DECISION_EXECUTED";
    private static final String ACTION_DECISION_BLOCKED = "DECISION_BLOCKED";
    private static final String ACTION_DECISION_FAILED = "DECISION_FAILED";
    private static final int DEFAULT_LIMIT = 6;
    private static final int MAX_QUERY_LIMIT = 200;
    private static final int DEFAULT_HEALTH_SAMPLE_LIMIT = 120;
    private static final int MAX_PROMPT_PREVIEW_CHARS = 220;
    private static final int MAX_RESPONSE_PREVIEW_CHARS = 360;
    private static final int MAX_ASSISTANT_SUMMARIES = 8;
    private static final int MAX_FAILURE_PREVIEW = 5;

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordSuccess(String runId,
                              String assistantName,
                              String requestedModel,
                              String actualModel,
                              int attempt,
                              long durationMs,
                              String finishReason,
                              String systemPrompt,
                              String userPrompt,
                              String responseContent,
                              Class<?> responseType) {
        writeAuditLog(
            AGENT_ENTITY_TYPE,
            defaultText(assistantName, "unspecified-assistant"),
            AGENT_MODULE_NAME,
            "SUCCESS",
            DEFAULT_AUDIT_ACTION_TYPE,
            truncate(StringUtils.hasText(actualModel) ? actualModel.trim() : requestedModel, 256),
            buildRequestPayload(runId, assistantName, requestedModel, systemPrompt, userPrompt, responseType),
            buildResultPayload(runId, "SUCCESS", actualModel, attempt, durationMs, finishReason, responseContent, null),
            "AI assistant completed successfully"
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(String runId,
                              String actionType,
                              String requestedModel,
                              String actualModel,
                              int attempt,
                              Long durationMs,
                              String finishReason,
                              String assistantName,
                              String systemPrompt,
                              String userPrompt,
                              String responseContent,
                              String errorMessage,
                              Class<?> responseType) {
        String normalizedActionType = normalizeActionType(actionType);
        writeAuditLog(
            AGENT_ENTITY_TYPE,
            defaultText(assistantName, "unspecified-assistant"),
            AGENT_MODULE_NAME,
            normalizedActionType,
            DEFAULT_AUDIT_ACTION_TYPE,
            truncate(StringUtils.hasText(actualModel) ? actualModel.trim() : requestedModel, 256),
            buildRequestPayload(runId, assistantName, requestedModel, systemPrompt, userPrompt, responseType),
            buildResultPayload(
                runId,
                normalizedActionType,
                actualModel,
                attempt,
                durationMs,
                finishReason,
                responseContent,
                errorMessage
            ),
            buildRemark(actionType, errorMessage)
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordDecisionProposal(AgentDecisionProposal proposal) {
        writeAuditLog(
            DECISION_ENTITY_TYPE,
            proposal.decisionId(),
            DECISION_MODULE_NAME,
            ACTION_PROPOSAL_CREATED,
            DEFAULT_AUDIT_ACTION_TYPE,
            truncate(proposal.assistantName(), 256),
            toJson(new DecisionContextPayload(
                proposal.decisionId(),
                proposal.assistantName(),
                proposal.entityType(),
                proposal.targetId(),
                proposal.targetStatus(),
                proposal.operatorId(),
                proposal.operatorName(),
                proposal.agentRunId(),
                proposal.model()
            )),
            toJson(new DecisionProposalPayload(
                proposal.decisionId(),
                "PROPOSED",
                proposal.agentRunId(),
                proposal.model(),
                proposal.recommendedAction(),
                proposal.canApplyDirectly(),
                proposal.summary(),
                proposal.suggestedNote(),
                proposal.decisionReasons(),
                proposal.riskFlags(),
                proposal.missingInformation(),
                proposal.needsHumanReview(),
                proposal.confidence()
            )),
            truncate(
                "AI audit decision proposed for " + proposal.entityType() + "#" + proposal.targetId()
                    + " with action " + proposal.recommendedAction(),
                200
            )
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordDecisionExecuted(String decisionId,
                                       String assistantName,
                                       String entityType,
                                       Long targetId,
                                       String targetStatus,
                                       String agentRunId,
                                       Long operatorId,
                                       String operatorName,
                                       String appliedAction,
                                       String appliedNote,
                                       String resultStatus) {
        recordDecisionOutcome(
            ACTION_DECISION_EXECUTED,
            "EXECUTED",
            decisionId,
            assistantName,
            entityType,
            targetId,
            targetStatus,
            agentRunId,
            operatorId,
            operatorName,
            appliedAction,
            appliedNote,
            resultStatus,
            null
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordDecisionBlocked(String decisionId,
                                      String assistantName,
                                      String entityType,
                                      Long targetId,
                                      String targetStatus,
                                      String agentRunId,
                                      Long operatorId,
                                      String operatorName,
                                      String appliedAction,
                                      String appliedNote,
                                      String errorMessage) {
        recordDecisionOutcome(
            ACTION_DECISION_BLOCKED,
            "BLOCKED",
            decisionId,
            assistantName,
            entityType,
            targetId,
            targetStatus,
            agentRunId,
            operatorId,
            operatorName,
            appliedAction,
            appliedNote,
            targetStatus,
            errorMessage
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordDecisionFailed(String decisionId,
                                     String assistantName,
                                     String entityType,
                                     Long targetId,
                                     String targetStatus,
                                     String agentRunId,
                                     Long operatorId,
                                     String operatorName,
                                     String appliedAction,
                                     String appliedNote,
                                     String errorMessage) {
        recordDecisionOutcome(
            ACTION_DECISION_FAILED,
            "FAILED",
            decisionId,
            assistantName,
            entityType,
            targetId,
            targetStatus,
            agentRunId,
            operatorId,
            operatorName,
            appliedAction,
            appliedNote,
            targetStatus,
            errorMessage
        );
    }

    public AgentDecisionProposalSnapshot requireDecisionProposal(String decisionId) {
        String normalizedDecisionId = trimToNull(decisionId);
        if (normalizedDecisionId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "AI decisionId 不能为空");
        }

        AgentDecisionProposalSnapshot snapshot = jdbcTemplate.query(
            """
                SELECT *
                FROM (
                    SELECT AUDIT_ID,
                           DBMS_LOB.SUBSTR(OLD_DATA, 4000, 1) AS OLD_DATA_FULL,
                           DBMS_LOB.SUBSTR(NEW_DATA, 4000, 1) AS NEW_DATA_FULL,
                           CHANGED_AT
                    FROM BUSINESS_AUDIT_LOG
                    WHERE ENTITY_TYPE = ?
                      AND ENTITY_KEY = ?
                      AND MODULE_NAME = ?
                      AND ACTION_NAME = ?
                    ORDER BY CHANGED_AT DESC, AUDIT_ID DESC
                )
                WHERE ROWNUM <= 1
                """,
            ps -> {
                ps.setString(1, DECISION_ENTITY_TYPE);
                ps.setString(2, normalizedDecisionId);
                ps.setString(3, DECISION_MODULE_NAME);
                ps.setString(4, ACTION_PROPOSAL_CREATED);
            },
            rs -> {
                if (!rs.next()) {
                    return null;
                }
                JsonNode context = parseJson(rs.getString("OLD_DATA_FULL"));
                JsonNode proposal = parseJson(rs.getString("NEW_DATA_FULL"));
                return new AgentDecisionProposalSnapshot(
                    rs.getLong("AUDIT_ID"),
                    normalizedDecisionId,
                    textValue(context, "assistantName"),
                    textValue(context, "entityType"),
                    longValue(context, "targetId"),
                    textValue(context, "targetStatus"),
                    textValue(context, "agentRunId"),
                    textValue(context, "model"),
                    textValue(proposal, "recommendedAction"),
                    booleanValue(proposal, "canApplyDirectly"),
                    textValue(proposal, "summary"),
                    textValue(proposal, "suggestedNote"),
                    stringListValue(proposal, "decisionReasons"),
                    stringListValue(proposal, "riskFlags"),
                    stringListValue(proposal, "missingInformation"),
                    booleanValue(proposal, "needsHumanReview"),
                    textValue(proposal, "confidence"),
                    longValue(context, "operatorId"),
                    textValue(context, "operatorName"),
                    toLocalDateTime(rs.getTimestamp("CHANGED_AT"))
                );
            }
        );

        if (snapshot == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "AI 决策提案不存在");
        }
        return snapshot;
    }

    public boolean hasExecutedDecision(String decisionId) {
        String normalizedDecisionId = trimToNull(decisionId);
        if (normalizedDecisionId == null) {
            return false;
        }
        Long count = jdbcTemplate.query(
            """
                SELECT COUNT(1)
                FROM BUSINESS_AUDIT_LOG
                WHERE ENTITY_TYPE = ?
                  AND ENTITY_KEY = ?
                  AND MODULE_NAME = ?
                  AND ACTION_NAME = ?
                """,
            ps -> {
                ps.setString(1, DECISION_ENTITY_TYPE);
                ps.setString(2, normalizedDecisionId);
                ps.setString(3, DECISION_MODULE_NAME);
                ps.setString(4, ACTION_DECISION_EXECUTED);
            },
            rs -> rs.next() ? rs.getLong(1) : 0L
        );
        return count != null && count > 0L;
    }

    public List<AgentRunSnapshot> recentRuns(int limit) {
        return recentRuns(limit, null, null);
    }

    public List<AgentRunSnapshot> recentRuns(int limit, LocalDateTime startTime, LocalDateTime endTime) {
        int safeLimit = clampLimit(limit);
        StringBuilder sql = new StringBuilder("""
            SELECT *
            FROM (
                SELECT AUDIT_ID,
                       ENTITY_KEY,
                       ACTION_TYPE,
                       DB_USER_NAME,
                       CLIENT_IDENTIFIER,
                       MODULE_NAME,
                       ACTION_NAME,
                       CHANGED_AT,
                       DBMS_LOB.SUBSTR(OLD_DATA, 2000, 1) AS OLD_DATA_PREVIEW,
                       DBMS_LOB.SUBSTR(NEW_DATA, 2000, 1) AS NEW_DATA_PREVIEW,
                       REMARK
                FROM BUSINESS_AUDIT_LOG
                WHERE ENTITY_TYPE = ?
            """);

        List<Object> params = new ArrayList<>();
        params.add(AGENT_ENTITY_TYPE);
        if (startTime != null) {
            sql.append(" AND CHANGED_AT >= ?");
            params.add(Timestamp.valueOf(startTime));
        }
        if (endTime != null) {
            sql.append(" AND CHANGED_AT <= ?");
            params.add(Timestamp.valueOf(endTime));
        }
        sql.append("""
                 ORDER BY CHANGED_AT DESC, AUDIT_ID DESC
            )
            WHERE ROWNUM <= ?
            """);
        params.add(safeLimit);

        return jdbcTemplate.query(
            sql.toString(),
            ps -> {
                for (int index = 0; index < params.size(); index++) {
                    Object value = params.get(index);
                    if (value instanceof Timestamp timestamp) {
                        ps.setTimestamp(index + 1, timestamp);
                    } else {
                        ps.setObject(index + 1, value);
                    }
                }
            },
            (rs, rowNum) -> {
                JsonNode requestPayload = parseJson(rs.getString("OLD_DATA_PREVIEW"));
                JsonNode resultPayload = parseJson(rs.getString("NEW_DATA_PREVIEW"));
                String actionName = rs.getString("ACTION_NAME");
                return new AgentRunSnapshot(
                    rs.getLong("AUDIT_ID"),
                    rs.getString("ENTITY_KEY"),
                    StringUtils.hasText(actionName) ? actionName : rs.getString("ACTION_TYPE"),
                    rs.getString("DB_USER_NAME"),
                    rs.getString("CLIENT_IDENTIFIER"),
                    rs.getString("MODULE_NAME"),
                    actionName,
                    toLocalDateTime(rs.getTimestamp("CHANGED_AT")),
                    requestPayload,
                    resultPayload,
                    rs.getString("REMARK")
                );
            }
        );
    }

    public AgentHealthSnapshot healthSnapshot(LocalDateTime startTime, LocalDateTime endTime) {
        return healthSnapshot(DEFAULT_HEALTH_SAMPLE_LIMIT, startTime, endTime);
    }

    public AgentHealthSnapshot healthSnapshot(int sampleLimit, LocalDateTime startTime, LocalDateTime endTime) {
        List<AgentRunSnapshot> runs = recentRuns(sampleLimit, startTime, endTime);
        long totalRuns = runs.size();
        long successCount = runs.stream().filter(this::isSuccess).count();
        long nonSuccessCount = totalRuns - successCount;
        Long averageDurationMs = averageDuration(runs);
        Long maxDurationMs = maxDuration(runs);
        LocalDateTime latestRunAt = runs.isEmpty() ? null : runs.get(0).changedAt();

        LinkedHashMap<String, MutableAssistantSummary> grouped = new LinkedHashMap<>();
        List<AgentFailureSignal> recentFailures = new ArrayList<>();
        for (AgentRunSnapshot run : runs) {
            String assistantName = defaultText(run.assistantName(), "unspecified-assistant");
            MutableAssistantSummary summary = grouped.computeIfAbsent(assistantName, MutableAssistantSummary::new);
            summary.accept(run);
            if (!isSuccess(run) && recentFailures.size() < MAX_FAILURE_PREVIEW) {
                recentFailures.add(new AgentFailureSignal(
                    runId(run),
                    assistantName,
                    runStatus(run),
                    errorMessage(run),
                    finishReason(run),
                    run.changedAt()
                ));
            }
        }

        List<AssistantHealthSignal> assistants = grouped.values().stream()
            .limit(MAX_ASSISTANT_SUMMARIES)
            .map(MutableAssistantSummary::toSignal)
            .toList();

        return new AgentHealthSnapshot(
            totalRuns,
            successCount,
            nonSuccessCount,
            percentage(successCount, totalRuns),
            averageDurationMs,
            maxDurationMs,
            latestRunAt,
            startTime,
            endTime,
            assistants,
            recentFailures
        );
    }

    private void writeAuditLog(String entityType,
                               String entityKey,
                               String moduleName,
                               String actionName,
                               String actionType,
                               String clientIdentifier,
                               String oldData,
                               String newData,
                               String remark) {
        String normalizedEntityType = defaultText(entityType, AGENT_ENTITY_TYPE);
        String normalizedEntityKey = defaultText(entityKey, "unknown");
        String normalizedActionType = normalizeActionType(actionType);
        String normalizedActionName = defaultText(actionName, normalizedActionType);
        String normalizedModuleName = defaultText(moduleName, AGENT_MODULE_NAME);
        String normalizedClientIdentifier = truncate(clientIdentifier, 256);

        try {
            jdbcTemplate.execute((Connection connection) -> {
                try {
                    setClientIdentifier(connection, normalizedClientIdentifier);
                    setModule(connection, normalizedModuleName, normalizedActionName);
                    callWriteBusinessAuditLog(
                        connection,
                        normalizedEntityType,
                        normalizedEntityKey,
                        normalizedActionType,
                        oldData,
                        newData,
                        remark
                    );
                } finally {
                    clearModule(connection);
                    clearClientIdentifier(connection);
                }
                return null;
            });
        } catch (DataAccessException ex) {
            log.warn(
                "AI agent audit persistence skipped entityType={} entityKey={} actionName={} message={}",
                normalizedEntityType,
                normalizedEntityKey,
                normalizedActionName,
                ex.getMessage()
            );
        }
    }

    private void recordDecisionOutcome(String actionName,
                                       String executionStatus,
                                       String decisionId,
                                       String assistantName,
                                       String entityType,
                                       Long targetId,
                                       String targetStatus,
                                       String agentRunId,
                                       Long operatorId,
                                       String operatorName,
                                       String appliedAction,
                                       String appliedNote,
                                       String resultStatus,
                                       String errorMessage) {
        String normalizedDecisionId = defaultText(decisionId, "unknown-decision");
        writeAuditLog(
            DECISION_ENTITY_TYPE,
            normalizedDecisionId,
            DECISION_MODULE_NAME,
            actionName,
            DEFAULT_AUDIT_ACTION_TYPE,
            truncate(assistantName, 256),
            toJson(new DecisionContextPayload(
                normalizedDecisionId,
                assistantName,
                entityType,
                targetId,
                targetStatus,
                operatorId,
                operatorName,
                agentRunId,
                null
            )),
            toJson(new DecisionExecutionPayload(
                normalizedDecisionId,
                executionStatus,
                agentRunId,
                appliedAction,
                appliedNote,
                resultStatus,
                trimToNull(errorMessage)
            )),
            truncate(
                "AI audit decision " + executionStatus.toLowerCase() + " for " + entityType + "#" + targetId
                    + (StringUtils.hasText(errorMessage) ? ": " + errorMessage.trim() : ""),
                200
            )
        );
    }

    private void callWriteBusinessAuditLog(Connection connection,
                                           String entityType,
                                           String entityKey,
                                           String actionType,
                                           String oldData,
                                           String newData,
                                           String remark) {
        try (CallableStatement statement = connection.prepareCall("{call write_business_audit_log(?, ?, ?, ?, ?, ?)}")) {
            statement.setString(1, truncate(entityType, 50));
            statement.setString(2, truncate(entityKey, 200));
            statement.setString(3, truncate(actionType, 20));
            statement.setString(4, oldData);
            statement.setString(5, newData);
            statement.setString(6, truncate(remark, 200));
            statement.execute();
        } catch (SQLException ex) {
            throw new org.springframework.jdbc.UncategorizedSQLException(
                "call write_business_audit_log",
                "{call write_business_audit_log(?, ?, ?, ?, ?, ?)}",
                ex
            );
        }
    }

    private void setClientIdentifier(Connection connection, String clientIdentifier) {
        if (!StringUtils.hasText(clientIdentifier)) {
            return;
        }
        try (CallableStatement statement = connection.prepareCall("{call DBMS_SESSION.SET_IDENTIFIER(?)}")) {
            statement.setString(1, clientIdentifier);
            statement.execute();
        } catch (SQLException ex) {
            log.debug("Unable to set Oracle client identifier for AI agent audit: {}", ex.getMessage());
        }
    }

    private void clearClientIdentifier(Connection connection) {
        try (CallableStatement statement = connection.prepareCall("{call DBMS_SESSION.CLEAR_IDENTIFIER}")) {
            statement.execute();
        } catch (SQLException ex) {
            log.debug("Unable to clear Oracle client identifier after AI agent audit: {}", ex.getMessage());
        }
    }

    private void setModule(Connection connection, String moduleName, String actionName) {
        try (CallableStatement statement = connection.prepareCall("{call DBMS_APPLICATION_INFO.SET_MODULE(?, ?)}")) {
            statement.setString(1, truncate(moduleName, 64));
            statement.setString(2, truncate(actionName, 64));
            statement.execute();
        } catch (SQLException ex) {
            log.debug("Unable to set Oracle module info for AI agent audit: {}", ex.getMessage());
        }
    }

    private void clearModule(Connection connection) {
        try (CallableStatement statement = connection.prepareCall("{call DBMS_APPLICATION_INFO.SET_MODULE(?, ?)}")) {
            statement.setNull(1, Types.VARCHAR);
            statement.setNull(2, Types.VARCHAR);
            statement.execute();
        } catch (SQLException ex) {
            log.debug("Unable to clear Oracle module info after AI agent audit: {}", ex.getMessage());
        }
    }

    private String buildRequestPayload(String runId,
                                       String assistantName,
                                       String requestedModel,
                                       String systemPrompt,
                                       String userPrompt,
                                       Class<?> responseType) {
        RequestPayload payload = new RequestPayload(
            runId,
            assistantName,
            requestedModel,
            responseType == null ? null : responseType.getSimpleName(),
            preview(systemPrompt, MAX_PROMPT_PREVIEW_CHARS),
            length(systemPrompt),
            preview(userPrompt, MAX_PROMPT_PREVIEW_CHARS),
            length(userPrompt)
        );
        return toJson(payload);
    }

    private String buildResultPayload(String runId,
                                      String runStatus,
                                      String actualModel,
                                      Integer attempt,
                                      Long durationMs,
                                      String finishReason,
                                      String responseContent,
                                      String errorMessage) {
        ResultPayload payload = new ResultPayload(
            runId,
            normalizeActionType(runStatus),
            actualModel,
            attempt,
            durationMs,
            trimToNull(finishReason),
            preview(responseContent, MAX_RESPONSE_PREVIEW_CHARS),
            length(responseContent),
            trimToNull(errorMessage)
        );
        return toJson(payload);
    }

    private String buildRemark(String actionType, String errorMessage) {
        String normalizedActionType = normalizeActionType(actionType);
        if (!StringUtils.hasText(errorMessage)) {
            return "AI assistant finished with status " + normalizedActionType;
        }
        return truncate("AI assistant finished with status " + normalizedActionType + ": " + errorMessage.trim(), 200);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.copy()
                .findAndRegisterModules()
                .setSerializationInclusion(JsonInclude.Include.NON_NULL)
                .writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            log.warn("Failed to serialize AI agent audit payload: {}", ex.getMessage());
            return "{\"serializationError\":true}";
        }
    }

    private JsonNode parseJson(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return objectMapper.readTree(value);
        } catch (JsonProcessingException ex) {
            return objectMapper.getNodeFactory().textNode(value);
        }
    }

    private boolean isSuccess(AgentRunSnapshot run) {
        return "SUCCESS".equalsIgnoreCase(runStatus(run));
    }

    private String runStatus(AgentRunSnapshot run) {
        String status = textValue(run.resultPayload(), "runStatus");
        if (StringUtils.hasText(status)) {
            return status;
        }
        return run.actionType();
    }

    private String runId(AgentRunSnapshot run) {
        String runId = textValue(run.resultPayload(), "runId");
        if (StringUtils.hasText(runId)) {
            return runId;
        }
        return textValue(run.requestPayload(), "runId");
    }

    private Long durationMs(AgentRunSnapshot run) {
        return longValue(run.resultPayload(), "durationMs");
    }

    private String errorMessage(AgentRunSnapshot run) {
        return textValue(run.resultPayload(), "errorMessage");
    }

    private String finishReason(AgentRunSnapshot run) {
        return textValue(run.resultPayload(), "finishReason");
    }

    private String textValue(JsonNode node, String fieldName) {
        JsonNode value = node == null ? null : node.get(fieldName);
        if (value == null || value.isNull()) {
            return null;
        }
        return value.asText();
    }

    private Long longValue(JsonNode node, String fieldName) {
        JsonNode value = node == null ? null : node.get(fieldName);
        if (value == null || value.isNull() || !value.canConvertToLong()) {
            return null;
        }
        return value.longValue();
    }

    private boolean booleanValue(JsonNode node, String fieldName) {
        JsonNode value = node == null ? null : node.get(fieldName);
        return value != null && !value.isNull() && value.asBoolean(false);
    }

    private List<String> stringListValue(JsonNode node, String fieldName) {
        JsonNode value = node == null ? null : node.get(fieldName);
        if (value == null || value.isNull() || !value.isArray()) {
            return List.of();
        }
        List<String> values = new ArrayList<>();
        value.forEach(item -> {
            if (item != null && !item.isNull() && StringUtils.hasText(item.asText())) {
                values.add(item.asText().trim());
            }
        });
        return values;
    }

    private Long averageDuration(List<AgentRunSnapshot> runs) {
        long totalDuration = 0L;
        long counted = 0L;
        for (AgentRunSnapshot run : runs) {
            Long duration = durationMs(run);
            if (duration != null && duration >= 0) {
                totalDuration += duration;
                counted++;
            }
        }
        if (counted == 0L) {
            return null;
        }
        return Math.round(totalDuration / (double) counted);
    }

    private Long maxDuration(List<AgentRunSnapshot> runs) {
        Long max = null;
        for (AgentRunSnapshot run : runs) {
            Long duration = durationMs(run);
            if (duration == null) {
                continue;
            }
            max = max == null ? duration : Math.max(max, duration);
        }
        return max;
    }

    private int percentage(long numerator, long denominator) {
        if (denominator <= 0L) {
            return 0;
        }
        return (int) Math.round((numerator * 100.0d) / denominator);
    }

    private int clampLimit(int limit) {
        if (limit <= 0) {
            return DEFAULT_LIMIT;
        }
        return Math.min(limit, MAX_QUERY_LIMIT);
    }

    private String normalizeActionType(String actionType) {
        if (!StringUtils.hasText(actionType)) {
            return "UNKNOWN";
        }
        return actionType.trim().toUpperCase();
    }

    private String preview(String value, int maxChars) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim().replaceAll("\\s+", " ");
        if (normalized.length() <= maxChars) {
            return normalized;
        }
        return normalized.substring(0, maxChars) + "...";
    }

    private Integer length(String value) {
        return value == null ? null : value.length();
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String truncate(String value, int maxChars) {
        if (!StringUtils.hasText(value)) {
            return value;
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxChars ? trimmed : trimmed.substring(0, maxChars);
    }

    private String defaultText(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim() : fallback;
    }

    private LocalDateTime toLocalDateTime(Timestamp value) {
        return value == null ? null : value.toLocalDateTime();
    }

    private record RequestPayload(
        String runId,
        String assistantName,
        String requestedModel,
        String responseType,
        String systemPromptPreview,
        Integer systemPromptChars,
        String userPromptPreview,
        Integer userPromptChars
    ) {
    }

    private record ResultPayload(
        String runId,
        String runStatus,
        String actualModel,
        Integer attempt,
        Long durationMs,
        String finishReason,
        String responsePreview,
        Integer responseChars,
        String errorMessage
    ) {
    }

    private record DecisionContextPayload(
        String decisionId,
        String assistantName,
        String entityType,
        Long targetId,
        String targetStatus,
        Long operatorId,
        String operatorName,
        String agentRunId,
        String model
    ) {
    }

    private record DecisionProposalPayload(
        String decisionId,
        String decisionStatus,
        String agentRunId,
        String model,
        String recommendedAction,
        boolean canApplyDirectly,
        String summary,
        String suggestedNote,
        List<String> decisionReasons,
        List<String> riskFlags,
        List<String> missingInformation,
        boolean needsHumanReview,
        String confidence
    ) {
    }

    private record DecisionExecutionPayload(
        String decisionId,
        String executionStatus,
        String agentRunId,
        String appliedAction,
        String appliedNote,
        String resultStatus,
        String errorMessage
    ) {
    }

    private static final class MutableAssistantSummary {

        private final String assistantName;
        private long totalRuns;
        private long successCount;
        private long nonSuccessCount;
        private long durationTotal;
        private long durationCount;
        private Long maxDurationMs;
        private String lastRunId;
        private String lastRunStatus;
        private LocalDateTime lastRunAt;

        private MutableAssistantSummary(String assistantName) {
            this.assistantName = assistantName;
        }

        private void accept(AgentRunSnapshot run) {
            totalRuns++;
            String status = defaultStatus(run);
            if ("SUCCESS".equalsIgnoreCase(status)) {
                successCount++;
            } else {
                nonSuccessCount++;
            }
            Long duration = extractDuration(run);
            if (duration != null && duration >= 0) {
                durationTotal += duration;
                durationCount++;
                maxDurationMs = maxDurationMs == null ? duration : Math.max(maxDurationMs, duration);
            }
            if (lastRunAt == null) {
                lastRunAt = run.changedAt();
                lastRunStatus = status;
                lastRunId = extractRunId(run);
            }
        }

        private AssistantHealthSignal toSignal() {
            Long averageDurationMs = durationCount == 0 ? null : Math.round(durationTotal / (double) durationCount);
            int successRatePercent = totalRuns == 0 ? 0 : (int) Math.round((successCount * 100.0d) / totalRuns);
            return new AssistantHealthSignal(
                assistantName,
                totalRuns,
                successCount,
                nonSuccessCount,
                successRatePercent,
                averageDurationMs,
                maxDurationMs,
                lastRunStatus,
                lastRunAt,
                lastRunId
            );
        }

        private static String defaultStatus(AgentRunSnapshot run) {
            JsonNode resultPayload = run.resultPayload();
            JsonNode value = resultPayload == null ? null : resultPayload.get("runStatus");
            if (value == null || value.isNull()) {
                return run.actionType();
            }
            return value.asText();
        }

        private static String extractRunId(AgentRunSnapshot run) {
            JsonNode resultPayload = run.resultPayload();
            JsonNode requestPayload = run.requestPayload();
            JsonNode resultValue = resultPayload == null ? null : resultPayload.get("runId");
            if (resultValue != null && !resultValue.isNull() && StringUtils.hasText(resultValue.asText())) {
                return resultValue.asText();
            }
            JsonNode requestValue = requestPayload == null ? null : requestPayload.get("runId");
            return requestValue == null || requestValue.isNull() ? null : requestValue.asText();
        }

        private static Long extractDuration(AgentRunSnapshot run) {
            JsonNode resultPayload = run.resultPayload();
            JsonNode value = resultPayload == null ? null : resultPayload.get("durationMs");
            if (value == null || value.isNull() || !value.canConvertToLong()) {
                return null;
            }
            return value.longValue();
        }
    }

    public record AgentRunSnapshot(
        long auditId,
        String assistantName,
        String actionType,
        String dbUserName,
        String clientIdentifier,
        String moduleName,
        String actionName,
        LocalDateTime changedAt,
        JsonNode requestPayload,
        JsonNode resultPayload,
        String remark
    ) {
    }

    public record AgentHealthSnapshot(
        long totalRuns,
        long successCount,
        long nonSuccessCount,
        int successRatePercent,
        Long averageDurationMs,
        Long maxDurationMs,
        LocalDateTime latestRunAt,
        LocalDateTime startTime,
        LocalDateTime endTime,
        List<AssistantHealthSignal> assistants,
        List<AgentFailureSignal> recentFailures
    ) {
    }

    public record AssistantHealthSignal(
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

    public record AgentFailureSignal(
        String runId,
        String assistantName,
        String runStatus,
        String errorMessage,
        String finishReason,
        LocalDateTime changedAt
    ) {
    }

    public record AgentDecisionProposal(
        String decisionId,
        String assistantName,
        String entityType,
        Long targetId,
        String targetStatus,
        Long operatorId,
        String operatorName,
        String agentRunId,
        String model,
        String recommendedAction,
        boolean canApplyDirectly,
        String summary,
        String suggestedNote,
        List<String> decisionReasons,
        List<String> riskFlags,
        List<String> missingInformation,
        boolean needsHumanReview,
        String confidence
    ) {
    }

    public record AgentDecisionProposalSnapshot(
        long auditId,
        String decisionId,
        String assistantName,
        String entityType,
        Long targetId,
        String targetStatus,
        String agentRunId,
        String model,
        String recommendedAction,
        boolean canApplyDirectly,
        String summary,
        String suggestedNote,
        List<String> decisionReasons,
        List<String> riskFlags,
        List<String> missingInformation,
        boolean needsHumanReview,
        String confidence,
        Long operatorId,
        String operatorName,
        LocalDateTime createdAt
    ) {
    }
}
