package com.campus.trade.service;

import com.campus.trade.dto.DatabaseDtos;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OracleFeatureService {

    private final JdbcTemplate jdbcTemplate;
    private final OracleAnalyticsService oracleAnalyticsService;

    @Value("${app.database.expected-schema-user:CAMPUS_TRADE_APP}")
    private String expectedSchemaUser;

    @Value("${app.database.expected-default-tablespace:CAMPUS_TRADE_DATA}")
    private String expectedDefaultTablespace;

    @Value("${app.database.expected-index-tablespace:CAMPUS_TRADE_IDX}")
    private String expectedIndexTablespace;

    @Value("${app.database.expected-lob-tablespace:CAMPUS_TRADE_LOB}")
    private String expectedLobTablespace;

    public DatabaseDtos.OracleFeatureStatus oracleFeatureStatus() {
        String currentSchemaUser = querySingleString("SELECT USER FROM DUAL");
        String defaultTablespace = querySingleString("SELECT DEFAULT_TABLESPACE FROM USER_USERS");

        List<String> tables = querySingleColumn(
            "SELECT TABLE_NAME FROM USER_TABLES ORDER BY TABLE_NAME"
        );
        List<String> primaryKeys = querySingleColumn(
            "SELECT CONSTRAINT_NAME FROM USER_CONSTRAINTS WHERE CONSTRAINT_TYPE = 'P' ORDER BY CONSTRAINT_NAME"
        );
        List<String> foreignKeys = querySingleColumn(
            "SELECT CONSTRAINT_NAME FROM USER_CONSTRAINTS WHERE CONSTRAINT_TYPE = 'R' ORDER BY CONSTRAINT_NAME"
        );
        List<String> indexes = querySingleColumn(
            "SELECT INDEX_NAME FROM USER_INDEXES ORDER BY INDEX_NAME"
        );
        List<String> views = querySingleColumn(
            "SELECT VIEW_NAME FROM USER_VIEWS ORDER BY VIEW_NAME"
        );
        List<String> sequences = querySingleColumn(
            "SELECT SEQUENCE_NAME FROM USER_SEQUENCES ORDER BY SEQUENCE_NAME"
        );
        List<String> triggers = querySingleColumn(
            "SELECT TRIGGER_NAME FROM USER_TRIGGERS ORDER BY TRIGGER_NAME"
        );
        List<String> procedures = querySingleColumn(
            """
                SELECT OBJECT_NAME
                FROM USER_OBJECTS
                WHERE OBJECT_TYPE = 'PROCEDURE'
                  AND STATUS = 'VALID'
                ORDER BY OBJECT_NAME
                """
        );
        List<String> functions = querySingleColumn(
            """
                SELECT OBJECT_NAME
                FROM USER_OBJECTS
                WHERE OBJECT_TYPE = 'FUNCTION'
                  AND STATUS = 'VALID'
                ORDER BY OBJECT_NAME
                """
        );
        List<DatabaseDtos.MaterializedViewStatus> materializedViews = jdbcTemplate.query(
            """
                SELECT MVIEW_NAME,
                       REFRESH_METHOD,
                       REFRESH_MODE,
                       STALENESS,
                       LAST_REFRESH_DATE
                FROM USER_MVIEWS
                ORDER BY MVIEW_NAME
                """,
            (rs, rowNum) -> new DatabaseDtos.MaterializedViewStatus(
                rs.getString("MVIEW_NAME"),
                rs.getString("REFRESH_METHOD"),
                rs.getString("REFRESH_MODE"),
                rs.getString("STALENESS"),
                toLocalDateTime(rs.getTimestamp("LAST_REFRESH_DATE"))
            )
        );
        List<DatabaseDtos.SchedulerJobStatus> schedulerJobs = jdbcTemplate.query(
            """
                SELECT J.JOB_NAME,
                       J.ENABLED,
                       J.STATE,
                       J.REPEAT_INTERVAL,
                       CAST(J.LAST_START_DATE AS DATE) AS LAST_START_DATE,
                       CAST(J.NEXT_RUN_DATE AS DATE) AS NEXT_RUN_DATE,
                       (
                           SELECT D.STATUS
                           FROM USER_SCHEDULER_JOB_RUN_DETAILS D
                           WHERE D.JOB_NAME = J.JOB_NAME
                             AND D.LOG_ID = (
                                 SELECT MAX(D2.LOG_ID)
                                 FROM USER_SCHEDULER_JOB_RUN_DETAILS D2
                                 WHERE D2.JOB_NAME = J.JOB_NAME
                             )
                       ) AS LAST_RUN_STATUS
                FROM USER_SCHEDULER_JOBS J
                ORDER BY J.JOB_NAME
                """,
            (rs, rowNum) -> new DatabaseDtos.SchedulerJobStatus(
                rs.getString("JOB_NAME"),
                "TRUE".equalsIgnoreCase(rs.getString("ENABLED")),
                rs.getString("STATE"),
                rs.getString("REPEAT_INTERVAL"),
                toLocalDateTime(rs.getTimestamp("LAST_START_DATE")),
                toLocalDateTime(rs.getTimestamp("NEXT_RUN_DATE")),
                rs.getString("LAST_RUN_STATUS")
            )
        );
        List<String> tableTablespaces = querySingleColumn(
            """
                SELECT DISTINCT TABLESPACE_NAME
                FROM USER_TABLES
                WHERE TABLESPACE_NAME IS NOT NULL
                ORDER BY TABLESPACE_NAME
                """
        );
        List<String> indexTablespaces = querySingleColumn(
            """
                SELECT DISTINCT TABLESPACE_NAME
                FROM USER_INDEXES
                WHERE TABLESPACE_NAME IS NOT NULL
                ORDER BY TABLESPACE_NAME
                """
        );
        List<String> lobTablespaces = querySingleColumn(
            """
                SELECT DISTINCT TABLESPACE_NAME
                FROM USER_LOBS
                WHERE TABLESPACE_NAME IS NOT NULL
                ORDER BY TABLESPACE_NAME
                """
        );
        List<DatabaseDtos.LobColumnView> lobs = jdbcTemplate.query(
            """
                SELECT c.TABLE_NAME, c.COLUMN_NAME, c.DATA_TYPE, l.TABLESPACE_NAME
                FROM USER_TAB_COLUMNS c
                JOIN USER_LOBS l
                  ON l.TABLE_NAME = c.TABLE_NAME
                 AND l.COLUMN_NAME = c.COLUMN_NAME
                ORDER BY c.TABLE_NAME, c.COLUMN_NAME
                """,
            (rs, rowNum) -> new DatabaseDtos.LobColumnView(
                rs.getString("TABLE_NAME"),
                rs.getString("COLUMN_NAME"),
                rs.getString("DATA_TYPE"),
                rs.getString("TABLESPACE_NAME")
            )
        );
        List<String> databaseUsers = querySingleColumn(
            """
                SELECT USERNAME
                FROM ALL_USERS
                WHERE USERNAME IN (
                    'CAMPUS_TRADE_APP',
                    'CAMPUS_TRADE_RUNTIME',
                    'CAMPUS_TRADE_READONLY',
                    'CAMPUS_TRADE_AUDITOR'
                )
                ORDER BY USERNAME
                """
        );
        List<String> securityRoles = querySingleColumn(
            """
                SELECT ROLE_NAME
                FROM (
                    SELECT 'CAMPUS_TRADE_RUNTIME_ROLE' AS ROLE_NAME FROM DUAL
                    UNION ALL
                    SELECT 'CAMPUS_TRADE_READONLY_ROLE' FROM DUAL
                    UNION ALL
                    SELECT 'CAMPUS_TRADE_AUDIT_ROLE' FROM DUAL
                )
                WHERE EXISTS (
                    SELECT 1
                    FROM USER_TAB_PRIVS_MADE
                    WHERE GRANTEE = ROLE_NAME
                )
                ORDER BY ROLE_NAME
                """
        );
        List<DatabaseDtos.SecurityGrantView> securityGrants = jdbcTemplate.query(
            """
                SELECT GRANTEE, TABLE_NAME, PRIVILEGE
                FROM USER_TAB_PRIVS_MADE
                WHERE GRANTEE IN (
                    'CAMPUS_TRADE_RUNTIME_ROLE',
                    'CAMPUS_TRADE_READONLY_ROLE',
                    'CAMPUS_TRADE_AUDIT_ROLE'
                )
                ORDER BY GRANTEE, TABLE_NAME, PRIVILEGE
                """,
            (rs, rowNum) -> new DatabaseDtos.SecurityGrantView(
                rs.getString("GRANTEE"),
                rs.getString("TABLE_NAME"),
                rs.getString("PRIVILEGE")
            )
        );
        long auditLogCount = querySingleLongValue("SELECT COUNT(1) FROM BUSINESS_AUDIT_LOG");
        List<DatabaseDtos.AuditLogPreview> recentAuditLogs = jdbcTemplate.query(
            """
                SELECT *
                FROM (
                    SELECT AUDIT_ID,
                           ENTITY_TYPE,
                           ENTITY_KEY,
                           ACTION_TYPE,
                           DB_USER_NAME,
                           CLIENT_IDENTIFIER,
                           MODULE_NAME,
                           CHANGED_AT,
                           DBMS_LOB.SUBSTR(OLD_DATA, 260, 1) AS OLD_DATA_PREVIEW,
                           DBMS_LOB.SUBSTR(NEW_DATA, 260, 1) AS NEW_DATA_PREVIEW,
                           REMARK
                    FROM BUSINESS_AUDIT_LOG
                    ORDER BY CHANGED_AT DESC, AUDIT_ID DESC
                )
                WHERE ROWNUM <= 8
                """,
            (rs, rowNum) -> new DatabaseDtos.AuditLogPreview(
                rs.getLong("AUDIT_ID"),
                rs.getString("ENTITY_TYPE"),
                rs.getString("ENTITY_KEY"),
                rs.getString("ACTION_TYPE"),
                rs.getString("DB_USER_NAME"),
                rs.getString("CLIENT_IDENTIFIER"),
                rs.getString("MODULE_NAME"),
                toLocalDateTime(rs.getTimestamp("CHANGED_AT")),
                rs.getString("OLD_DATA_PREVIEW"),
                rs.getString("NEW_DATA_PREVIEW"),
                rs.getString("REMARK")
            )
        );

        boolean nonSystemUser = currentSchemaUser != null
            && !"SYSTEM".equalsIgnoreCase(currentSchemaUser)
            && !"SYS".equalsIgnoreCase(currentSchemaUser);
        boolean schemaMatchesExpected = expectedSchemaUser == null
            || expectedSchemaUser.isBlank()
            || expectedSchemaUser.equalsIgnoreCase(currentSchemaUser);
        boolean defaultTablespaceMatches = expectedDefaultTablespace == null
            || expectedDefaultTablespace.isBlank()
            || expectedDefaultTablespace.equalsIgnoreCase(defaultTablespace);
        boolean indexTablespaceMatches = expectedIndexTablespace == null
            || expectedIndexTablespace.isBlank()
            || indexTablespaces.stream().anyMatch(expectedIndexTablespace::equalsIgnoreCase);
        boolean lobTablespaceMatches = expectedLobTablespace == null
            || expectedLobTablespace.isBlank()
            || lobTablespaces.stream().anyMatch(expectedLobTablespace::equalsIgnoreCase);

        return new DatabaseDtos.OracleFeatureStatus(
            new DatabaseDtos.ConnectionUserView(
                currentSchemaUser,
                expectedSchemaUser,
                nonSystemUser,
                schemaMatchesExpected
            ),
            new DatabaseDtos.TablespaceView(
                defaultTablespace,
                expectedDefaultTablespace,
                defaultTablespaceMatches,
                expectedIndexTablespace,
                expectedLobTablespace,
                indexTablespaceMatches,
                lobTablespaceMatches,
                tableTablespaces,
                indexTablespaces,
                lobTablespaces
            ),
            new DatabaseDtos.OracleFeatureCounts(
                tables.size(),
                primaryKeys.size(),
                foreignKeys.size(),
                indexes.size(),
                views.size(),
                sequences.size(),
                triggers.size(),
                procedures.size(),
                functions.size(),
                lobs.size(),
                materializedViews.size(),
                schedulerJobs.size(),
                databaseUsers.size(),
                securityRoles.size(),
                auditLogCount
            ),
            tables,
            primaryKeys,
            foreignKeys,
            indexes,
            views,
            sequences,
            triggers,
            procedures,
            functions,
            lobs,
            buildRuntimeUsage(),
            new DatabaseDtos.SecurityLayerView(
                databaseUsers,
                securityRoles,
                securityGrants
            ),
            new DatabaseDtos.AuditFeatureView(
                auditLogCount,
                recentAuditLogs
            ),
            new DatabaseDtos.SchedulerSnapshotView(
                materializedViews,
                schedulerJobs,
                oracleAnalyticsService.tradeSnapshotPreview()
            )
        );
    }

    private DatabaseDtos.RuntimeUsageView buildRuntimeUsage() {
        Long sampleProductId = querySingleLong("SELECT MIN(PRODUCT_ID) FROM PRODUCT");
        Integer sampleProductAvailableQuantity = sampleProductId == null
            ? null
            : oracleAnalyticsService.productAvailableQuantity(sampleProductId);
        Long sampleUserId = querySingleLong("SELECT MIN(USER_ID) FROM USER_INFO");

        return new DatabaseDtos.RuntimeUsageView(
            sampleProductId,
            sampleProductAvailableQuantity,
            sampleUserId,
            sampleUserId == null ? null : oracleAnalyticsService.userTotalTradeAmount(sampleUserId),
            oracleAnalyticsService.hotProductsFromView().size(),
            oracleAnalyticsService.tradeSnapshotRowCount()
        );
    }

    @Transactional
    public void refreshTradeSnapshotNow() {
        oracleAnalyticsService.refreshTradeSnapshot();
    }

    private List<String> querySingleColumn(String sql) {
        return jdbcTemplate.query(sql, (rs, rowNum) -> rs.getString(1));
    }

    private String querySingleString(String sql) {
        return jdbcTemplate.query(sql, rs -> rs.next() ? rs.getString(1) : null);
    }

    private Long querySingleLong(String sql) {
        return jdbcTemplate.query(sql, rs -> {
            if (!rs.next()) {
                return null;
            }
            Number value = (Number) rs.getObject(1);
            return value == null ? null : value.longValue();
        });
    }

    private long querySingleLongValue(String sql) {
        Long value = querySingleLong(sql);
        return value == null ? 0L : value;
    }

    private LocalDateTime toLocalDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }
}
