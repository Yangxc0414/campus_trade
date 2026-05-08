package com.campus.trade.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class DatabaseDtos {

    private DatabaseDtos() {
    }

    public record ConnectionUserView(
        String currentSchemaUser,
        String expectedSchemaUser,
        boolean nonSystemUser,
        boolean matchesExpected
    ) {
    }

    public record TablespaceView(
        String defaultTablespace,
        String expectedDefaultTablespace,
        boolean defaultMatchesExpected,
        String expectedIndexTablespace,
        String expectedLobTablespace,
        boolean indexMatchesExpected,
        boolean lobMatchesExpected,
        List<String> tableTablespaces,
        List<String> indexTablespaces,
        List<String> lobTablespaces
    ) {
    }

    public record OracleFeatureCounts(
        int tableCount,
        int primaryKeyCount,
        int foreignKeyCount,
        int indexCount,
        int viewCount,
        int sequenceCount,
        int triggerCount,
        int procedureCount,
        int functionCount,
        int lobCount,
        int materializedViewCount,
        int schedulerJobCount,
        int securityUserCount,
        int securityRoleCount,
        long auditLogCount
    ) {
    }

    public record LobColumnView(
        String tableName,
        String columnName,
        String dataType,
        String tablespaceName
    ) {
    }

    public record RuntimeUsageView(
        Long sampleProductId,
        Integer sampleProductAvailableQuantity,
        Long sampleUserId,
        BigDecimal sampleUserTotalTradeAmount,
        int hotProductViewRowCount,
        int tradeSnapshotRowCount
    ) {
    }

    public record SecurityGrantView(
        String grantee,
        String objectName,
        String privilege
    ) {
    }

    public record SecurityLayerView(
        List<String> databaseUsers,
        List<String> roles,
        List<SecurityGrantView> grants
    ) {
    }

    public record AuditLogPreview(
        Long auditId,
        String entityType,
        String entityKey,
        String actionType,
        String dbUserName,
        String clientIdentifier,
        String moduleName,
        LocalDateTime changedAt,
        String oldDataPreview,
        String newDataPreview,
        String remark
    ) {
    }

    public record AuditFeatureView(
        long totalLogCount,
        List<AuditLogPreview> recentLogs
    ) {
    }

    public record MaterializedViewStatus(
        String viewName,
        String refreshMethod,
        String refreshMode,
        String staleness,
        LocalDateTime lastRefreshDate
    ) {
    }

    public record SchedulerJobStatus(
        String jobName,
        boolean enabled,
        String state,
        String repeatInterval,
        LocalDateTime lastStartDate,
        LocalDateTime nextRunDate,
        String lastRunStatus
    ) {
    }

    public record SnapshotRow(
        Long userId,
        String username,
        BigDecimal totalTradeAmount,
        Long buyerOrderCount,
        Long completedOrderCount,
        Long sellerOrderCount,
        Long publishedProductCount
    ) {
    }

    public record SchedulerSnapshotView(
        List<MaterializedViewStatus> materializedViews,
        List<SchedulerJobStatus> schedulerJobs,
        List<SnapshotRow> snapshotPreview
    ) {
    }

    public record OracleFeatureStatus(
        ConnectionUserView connectionUser,
        TablespaceView tablespaces,
        OracleFeatureCounts counts,
        List<String> tables,
        List<String> primaryKeys,
        List<String> foreignKeys,
        List<String> indexes,
        List<String> views,
        List<String> sequences,
        List<String> triggers,
        List<String> procedures,
        List<String> functions,
        List<LobColumnView> lobs,
        RuntimeUsageView runtimeUsage,
        SecurityLayerView securityLayer,
        AuditFeatureView auditFeature,
        SchedulerSnapshotView schedulerSnapshot
    ) {
    }
}
