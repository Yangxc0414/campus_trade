package com.campus.trade.config;

import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Order(0)
@RequiredArgsConstructor
public class OracleSchemaValidator implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    @Value("${app.database.validation-enabled:true}")
    private boolean validationEnabled;

    @Value("${app.database.enforce-non-system-user:true}")
    private boolean enforceNonSystemUser;

    @Value("${app.database.expected-schema-user:CAMPUS_TRADE_APP}")
    private String expectedSchemaUser;

    @Value("${app.database.expected-default-tablespace:CAMPUS_TRADE_DATA}")
    private String expectedDefaultTablespace;

    @Value("${app.database.expected-index-tablespace:CAMPUS_TRADE_IDX}")
    private String expectedIndexTablespace;

    @Value("${app.database.expected-lob-tablespace:CAMPUS_TRADE_LOB}")
    private String expectedLobTablespace;

    @Override
    public void run(ApplicationArguments args) {
        if (!validationEnabled) {
            return;
        }

        Map<String, Set<String>> requiredTableColumns = Map.ofEntries(
            Map.entry("USER_INFO", Set.of("USER_ID", "USERNAME", "PASSWORD", "EMAIL", "PHONE", "REGISTER_TIME", "ROLE")),
            Map.entry("CATEGORY", Set.of("CATEGORY_ID", "CATEGORY_NAME")),
            Map.entry("PRODUCT", Set.of("PRODUCT_ID", "PRODUCT_NAME", "DESCRIPTION", "PRICE", "SELLER_ID", "CATEGORY_ID",
                "STATUS", "LISTING_TYPE", "CREATE_TIME", "PRODUCT_IMAGE", "IMAGE_TYPE", "AUDIT_COMMENT", "TOTAL_QUANTITY",
                "SOLD_QUANTITY", "RESERVED_QUANTITY")),
            Map.entry("ORDERS", Set.of("ORDER_ID", "BUYER_ID", "ORDER_TIME", "TOTAL_PRICE", "ORDER_STATUS", "ORDER_REMARK",
                "EXPIRE_TIME")),
            Map.entry("ORDER_ITEM", Set.of("ITEM_ID", "ORDER_ID", "PRODUCT_ID", "QUANTITY", "PRICE")),
            Map.entry("REVIEW", Set.of("REVIEW_ID", "USER_ID", "PRODUCT_ID", "RATING", "DESCRIPTION_MATCH_SCORE",
                "COMMUNICATION_SCORE", "PUNCTUALITY_SCORE", "COMMENT_TEXT", "REVIEW_TIME")),
            Map.entry("REPORT", Set.of("REPORT_ID", "REPORTER_ID", "PRODUCT_ID", "REASON", "REPORT_TIME", "STATUS",
                "PROCESSED_NOTE", "PROCESSED_TIME")),
            Map.entry("USER_SESSION", Set.of("SESSION_ID", "USER_ID", "TOKEN", "LOGIN_TIME", "EXPIRE_TIME", "STATUS",
                "LOGOUT_TIME", "REVOKE_REASON", "CLIENT_INFO", "IP_ADDRESS")),
            Map.entry("PRODUCT_AUDIT_LOG", Set.of("LOG_ID", "PRODUCT_ID", "OPERATOR_ID", "ACTION_TYPE", "PREVIOUS_STATUS",
                "NEW_STATUS", "COMMENT_TEXT", "CREATE_TIME")),
            Map.entry("ORDER_STATUS_LOG", Set.of("LOG_ID", "ORDER_ID", "OPERATOR_ID", "ACTION_TYPE", "PREVIOUS_STATUS",
                "NEW_STATUS", "NOTE_TEXT", "CREATE_TIME")),
            Map.entry("CHAT_CONVERSATION", Set.of("CONVERSATION_ID", "PRODUCT_ID", "BUYER_ID", "SELLER_ID", "CREATE_TIME",
                "LAST_MESSAGE_TIME", "LAST_MESSAGE_TYPE", "LAST_MESSAGE_PREVIEW", "LAST_SENDER_ID", "BUYER_UNREAD_COUNT",
                "SELLER_UNREAD_COUNT")),
            Map.entry("CHAT_MESSAGE", Set.of("MESSAGE_ID", "CONVERSATION_ID", "SENDER_ID", "MESSAGE_TYPE", "MESSAGE_TEXT",
                "SHARE_PRODUCT_ID", "SHARE_PRODUCT_NAME", "SHARE_PRODUCT_PRICE", "SHARE_PRODUCT_STATUS",
                "SHARE_CATEGORY_NAME", "OFFER_PRICE", "OFFER_QUANTITY", "OFFER_STATUS", "OFFER_PARENT_MESSAGE_ID",
                "OFFER_ORDER_ID", "READ_BY_COUNTERPARTY", "READ_TIME", "CREATE_TIME")),
            Map.entry("SUPPORT_CONVERSATION", Set.of("CONVERSATION_ID", "USER_ID", "CREATE_TIME", "LAST_MESSAGE_TIME",
                "LAST_MESSAGE_PREVIEW", "LAST_SENDER_ID", "USER_UNREAD_COUNT", "ADMIN_UNREAD_COUNT")),
            Map.entry("SUPPORT_MESSAGE", Set.of("MESSAGE_ID", "CONVERSATION_ID", "SENDER_ID", "MESSAGE_TEXT",
                "READ_BY_COUNTERPARTY", "READ_TIME", "CREATE_TIME")),
            Map.entry("AGENT_DESK_SESSION", Set.of("SESSION_ID", "OWNER_ID", "TITLE", "CREATE_TIME", "LAST_MESSAGE_TIME",
                "LAST_MESSAGE_PREVIEW", "LAST_MESSAGE_ROLE", "MESSAGE_COUNT")),
            Map.entry("AGENT_DESK_MESSAGE", Set.of("MESSAGE_ID", "SESSION_ID", "SENDER_ID", "MESSAGE_ROLE", "MESSAGE_TEXT",
                "MESSAGE_INTENT", "PAYLOAD_JSON", "CREATE_TIME")),
            Map.entry("SYSTEM_NOTICE", Set.of("NOTICE_ID", "TITLE", "CONTENT", "NOTICE_TYPE", "NOTICE_STATUS", "PINNED",
                "CREATED_BY", "CREATED_TIME", "UPDATED_TIME")),
            Map.entry("USER_NOTIFICATION", Set.of("NOTIFICATION_ID", "USER_ID", "TITLE", "CONTENT", "NOTIFICATION_TYPE",
                "RELATED_ID", "TARGET_PATH", "READ_STATUS", "CREATE_TIME", "READ_TIME")),
            Map.entry("BUSINESS_AUDIT_LOG", Set.of("AUDIT_ID", "ENTITY_TYPE", "ENTITY_KEY", "ACTION_TYPE", "DB_USER_NAME",
                "CLIENT_IDENTIFIER", "MODULE_NAME", "ACTION_NAME", "CHANGED_AT", "OLD_DATA", "NEW_DATA", "REMARK"))
        );

        List<String> requiredSequences = List.of(
            "USER_SEQ", "CATEGORY_SEQ", "PRODUCT_SEQ", "ORDER_SEQ", "ORDER_ITEM_SEQ", "REVIEW_SEQ", "REPORT_SEQ",
            "SESSION_SEQ", "PRODUCT_AUDIT_LOG_SEQ", "ORDER_STATUS_LOG_SEQ", "CHAT_CONVERSATION_SEQ", "CHAT_MESSAGE_SEQ",
            "SUPPORT_CONVERSATION_SEQ", "SUPPORT_MESSAGE_SEQ", "AGENT_DESK_SESSION_SEQ", "AGENT_DESK_MESSAGE_SEQ",
            "NOTICE_SEQ", "USER_NOTIFICATION_SEQ", "BUSINESS_AUDIT_LOG_SEQ"
        );
        List<String> requiredIndexes = List.of(
            "IDX_PRODUCT_NAME", "IDX_PRODUCT_STATUS", "IDX_PRODUCT_SELLER_CREATE", "IDX_PRODUCT_CATEGORY_STATUS",
            "IDX_PRODUCT_STATUS_LISTING", "IDX_ORDER_BUYER", "IDX_ORDER_STATUS", "IDX_ORDER_STATUS_EXPIRE",
            "IDX_ORDER_ITEM_ORDER", "IDX_ORDER_ITEM_PRODUCT", "IDX_REVIEW_PRODUCT_TIME", "IDX_REPORT_STATUS",
            "IDX_REPORT_PRODUCT_STATUS_TIME", "IDX_REPORT_REPORTER_PRODUCT", "IDX_SESSION_USER", "IDX_SESSION_STATUS",
            "IDX_PRODUCT_AUDIT_PRODUCT", "IDX_ORDER_LOG_ORDER", "IDX_CHAT_CONV_BUYER", "IDX_CHAT_CONV_SELLER",
            "IDX_CHAT_MSG_CONV", "IDX_SUPPORT_CONV_USER", "IDX_SUPPORT_CONV_LAST_MESSAGE", "IDX_SUPPORT_MSG_CONV",
            "IDX_AGENT_DESK_SESSION_OWNER", "IDX_AGENT_DESK_MSG_SESSION",
            "IDX_NOTICE_STATUS", "IDX_USER_NOTIFICATION_USER", "IDX_BUSINESS_AUDIT_ENTITY", "IDX_BUSINESS_AUDIT_TIME",
            "IDX_MV_USER_TRADE_AMOUNT"
        );
        List<String> requiredTriggers = List.of(
            "TRG_USER_INFO_ID", "TRG_CATEGORY_ID", "TRG_PRODUCT_ID", "TRG_ORDERS_ID", "TRG_ORDER_ITEM_ID",
            "TRG_REVIEW_ID", "TRG_REPORT_ID", "TRG_SESSION_ID", "TRG_PRODUCT_AUDIT_LOG_ID", "TRG_ORDER_STATUS_LOG_ID",
            "TRG_CHAT_CONVERSATION_ID", "TRG_CHAT_MESSAGE_ID", "TRG_SUPPORT_CONVERSATION_ID", "TRG_SUPPORT_MESSAGE_ID",
            "TRG_AGENT_DESK_SESSION_ID", "TRG_AGENT_DESK_MESSAGE_ID", "TRG_NOTICE_ID", "TRG_NOTICE_TOUCH",
            "TRG_USER_NOTIFICATION_ID", "TRG_USER_NTF_READ_TIME",
            "TRG_BUSINESS_AUDIT_LOG_ID", "TRG_AUDIT_USER_INFO", "TRG_AUDIT_PRODUCT", "TRG_AUDIT_ORDERS",
            "TRG_AUDIT_SYSTEM_NOTICE"
        );
        List<ConstraintExpectation> requiredConstraints = List.of(
            new ConstraintExpectation("PK_USER_INFO", "P"),
            new ConstraintExpectation("UK_USER_INFO_USERNAME", "U"),
            new ConstraintExpectation("CK_USER_ROLE", "C"),
            new ConstraintExpectation("PK_CATEGORY", "P"),
            new ConstraintExpectation("UK_CATEGORY_NAME", "U"),
            new ConstraintExpectation("PK_PRODUCT", "P"),
            new ConstraintExpectation("FK_PRODUCT_SELLER", "R"),
            new ConstraintExpectation("FK_PRODUCT_CATEGORY", "R"),
            new ConstraintExpectation("CK_PRODUCT_PRICE", "C"),
            new ConstraintExpectation("CK_PRODUCT_TOTAL_QTY", "C"),
            new ConstraintExpectation("CK_PRODUCT_SOLD_QTY", "C"),
            new ConstraintExpectation("CK_PRODUCT_RESERVED_QTY", "C"),
            new ConstraintExpectation("CK_PRODUCT_QTY_BALANCE", "C"),
            new ConstraintExpectation("CK_PRODUCT_STATUS", "C"),
            new ConstraintExpectation("CK_PRODUCT_LISTING_TYPE", "C"),
            new ConstraintExpectation("CK_PRODUCT_LISTING_INVENTORY", "C"),
            new ConstraintExpectation("PK_ORDERS", "P"),
            new ConstraintExpectation("FK_ORDERS_BUYER", "R"),
            new ConstraintExpectation("CK_ORDER_TOTAL_PRICE", "C"),
            new ConstraintExpectation("CK_ORDER_STATUS", "C"),
            new ConstraintExpectation("PK_ORDER_ITEM", "P"),
            new ConstraintExpectation("FK_ORDER_ITEM_ORDER", "R"),
            new ConstraintExpectation("FK_ORDER_ITEM_PRODUCT", "R"),
            new ConstraintExpectation("CK_ORDER_ITEM_QUANTITY", "C"),
            new ConstraintExpectation("CK_ORDER_ITEM_PRICE", "C"),
            new ConstraintExpectation("PK_REVIEW", "P"),
            new ConstraintExpectation("FK_REVIEW_USER", "R"),
            new ConstraintExpectation("FK_REVIEW_PRODUCT", "R"),
            new ConstraintExpectation("CK_REVIEW_RATING", "C"),
            new ConstraintExpectation("CK_REVIEW_DESC_SCORE", "C"),
            new ConstraintExpectation("CK_REVIEW_COMM_SCORE", "C"),
            new ConstraintExpectation("CK_REVIEW_PUNCTUALITY_SCORE", "C"),
            new ConstraintExpectation("UK_REVIEW_USER_PRODUCT", "U"),
            new ConstraintExpectation("PK_REPORT", "P"),
            new ConstraintExpectation("FK_REPORT_USER", "R"),
            new ConstraintExpectation("FK_REPORT_PRODUCT", "R"),
            new ConstraintExpectation("CK_REPORT_STATUS", "C"),
            new ConstraintExpectation("PK_USER_SESSION", "P"),
            new ConstraintExpectation("UK_USER_SESSION_TOKEN", "U"),
            new ConstraintExpectation("FK_SESSION_USER", "R"),
            new ConstraintExpectation("CK_SESSION_STATUS", "C"),
            new ConstraintExpectation("PK_PRODUCT_AUDIT_LOG", "P"),
            new ConstraintExpectation("FK_PRODUCT_LOG_PRODUCT", "R"),
            new ConstraintExpectation("FK_PRODUCT_LOG_OPERATOR", "R"),
            new ConstraintExpectation("PK_ORDER_STATUS_LOG", "P"),
            new ConstraintExpectation("FK_ORDER_LOG_ORDER", "R"),
            new ConstraintExpectation("FK_ORDER_LOG_OPERATOR", "R"),
            new ConstraintExpectation("PK_CHAT_CONVERSATION", "P"),
            new ConstraintExpectation("FK_CHAT_CONV_PRODUCT", "R"),
            new ConstraintExpectation("FK_CHAT_CONV_BUYER", "R"),
            new ConstraintExpectation("FK_CHAT_CONV_SELLER", "R"),
            new ConstraintExpectation("FK_CHAT_CONV_LAST_SENDER", "R"),
            new ConstraintExpectation("UK_CHAT_CONV_PRODUCT_BUYER", "U"),
            new ConstraintExpectation("CK_CHAT_CONV_PARTICIPANTS", "C"),
            new ConstraintExpectation("CK_CHAT_CONV_BUYER_UNREAD", "C"),
            new ConstraintExpectation("CK_CHAT_CONV_SELLER_UNREAD", "C"),
            new ConstraintExpectation("CK_CHAT_LAST_MESSAGE_TYPE", "C"),
            new ConstraintExpectation("PK_CHAT_MESSAGE", "P"),
            new ConstraintExpectation("FK_CHAT_MSG_CONVERSATION", "R"),
            new ConstraintExpectation("FK_CHAT_MSG_SENDER", "R"),
            new ConstraintExpectation("CK_CHAT_MSG_TYPE", "C"),
            new ConstraintExpectation("CK_CHAT_MSG_READ", "C"),
            new ConstraintExpectation("CK_CHAT_MSG_OFFER_PRICE", "C"),
            new ConstraintExpectation("CK_CHAT_MSG_OFFER_QUANTITY", "C"),
            new ConstraintExpectation("CK_CHAT_MSG_OFFER_STATUS", "C"),
            new ConstraintExpectation("PK_SUPPORT_CONVERSATION", "P"),
            new ConstraintExpectation("UK_SUPPORT_CONV_USER", "U"),
            new ConstraintExpectation("FK_SUPPORT_CONV_USER", "R"),
            new ConstraintExpectation("FK_SUPPORT_CONV_LAST_SENDER", "R"),
            new ConstraintExpectation("CK_SUPPORT_CONV_USER_UNREAD", "C"),
            new ConstraintExpectation("CK_SUPPORT_CONV_ADMIN_UNREAD", "C"),
            new ConstraintExpectation("PK_SUPPORT_MESSAGE", "P"),
            new ConstraintExpectation("FK_SUPPORT_MSG_CONVERSATION", "R"),
            new ConstraintExpectation("FK_SUPPORT_MSG_SENDER", "R"),
            new ConstraintExpectation("CK_SUPPORT_MSG_READ", "C"),
            new ConstraintExpectation("PK_AGENT_DESK_SESSION", "P"),
            new ConstraintExpectation("FK_AGDS_SESSION_OWNER", "R"),
            new ConstraintExpectation("CK_AGDS_SESSION_MSG_COUNT", "C"),
            new ConstraintExpectation("CK_AGDS_SESSION_LAST_ROLE", "C"),
            new ConstraintExpectation("PK_AGENT_DESK_MESSAGE", "P"),
            new ConstraintExpectation("FK_AGDS_MSG_SESSION", "R"),
            new ConstraintExpectation("FK_AGDS_MSG_SENDER", "R"),
            new ConstraintExpectation("CK_AGDS_MSG_ROLE", "C"),
            new ConstraintExpectation("PK_SYSTEM_NOTICE", "P"),
            new ConstraintExpectation("FK_NOTICE_USER", "R"),
            new ConstraintExpectation("CK_NOTICE_TYPE", "C"),
            new ConstraintExpectation("CK_NOTICE_STATUS", "C"),
            new ConstraintExpectation("CK_NOTICE_PINNED", "C"),
            new ConstraintExpectation("PK_USER_NOTIFICATION", "P"),
            new ConstraintExpectation("FK_USER_NOTIFICATION_USER", "R"),
            new ConstraintExpectation("CK_USER_NOTIFICATION_READ", "C"),
            new ConstraintExpectation("PK_BUSINESS_AUDIT_LOG", "P"),
            new ConstraintExpectation("CK_BUSINESS_AUDIT_ACTION", "C")
        );

        validateSchemaUser();
        validateDefaultTablespace();
        requiredTableColumns.forEach(this::validateTableColumns);
        requiredSequences.forEach(sequence -> validateObject(sequence, "SEQUENCE"));
        requiredIndexes.forEach(this::validateIndex);
        requiredTriggers.forEach(trigger -> validateObject(trigger, "TRIGGER"));
        requiredConstraints.forEach(constraint -> validateConstraint(constraint.name(), constraint.type()));
        validateObject("HOT_PRODUCTS", "VIEW");
        validateObject("USER_TOTAL_TRADE", "PROCEDURE");
        validateObject("FN_PRODUCT_AVAILABLE_QTY", "FUNCTION");
        validateObject("WRITE_BUSINESS_AUDIT_LOG", "PROCEDURE");
        validateObject("REFRESH_USER_TRADE_SNAPSHOT", "PROCEDURE");
        validateObject("FN_AUDIT_ESCAPE", "FUNCTION");
        validateProductAvailableQuantityFunction();
        validateNormalIndexTablespaceLayout();
        validateTableColumns("HOT_PRODUCTS", Set.of("PRODUCT_ID", "PRODUCT_NAME", "SALES"));
        validateMaterializedView("MV_USER_TRADE_SNAPSHOT");
        validateMaterializedViewColumns("MV_USER_TRADE_SNAPSHOT", Set.of(
            "USER_ID", "USERNAME", "TOTAL_TRADE_AMOUNT", "BUYER_ORDER_COUNT",
            "COMPLETED_ORDER_COUNT", "SELLER_ORDER_COUNT", "PUBLISHED_PRODUCT_COUNT"
        ));
        validateSchedulerJob("JOB_REFRESH_TRADE_SNAPSHOT");
        validateUsers(List.of("CAMPUS_TRADE_APP", "CAMPUS_TRADE_RUNTIME", "CAMPUS_TRADE_READONLY", "CAMPUS_TRADE_AUDITOR"));
        validateGrantedPrivilege("CAMPUS_TRADE_RUNTIME_ROLE", "PRODUCT", "SELECT");
        validateGrantedPrivilege("CAMPUS_TRADE_RUNTIME_ROLE", "ORDERS", "UPDATE");
        validateGrantedPrivilege("CAMPUS_TRADE_READONLY_ROLE", "MV_USER_TRADE_SNAPSHOT", "SELECT");
        validateGrantedPrivilege("CAMPUS_TRADE_AUDIT_ROLE", "BUSINESS_AUDIT_LOG", "SELECT");
        validateLobTablespace("PRODUCT", "PRODUCT_IMAGE");
        validateLobTablespace("SYSTEM_NOTICE", "CONTENT");
        validateLobTablespace("AGENT_DESK_MESSAGE", "PAYLOAD_JSON");
        validateLobTablespace("BUSINESS_AUDIT_LOG", "OLD_DATA");
        validateLobTablespace("BUSINESS_AUDIT_LOG", "NEW_DATA");
    }

    private void validateTableColumns(String tableName, Set<String> requiredColumns) {
        Set<String> existingColumns = Set.copyOf(jdbcTemplate.query(
            """
                SELECT COLUMN_NAME
                FROM USER_TAB_COLUMNS
                WHERE TABLE_NAME = ?
                """,
            (rs, rowNum) -> rs.getString("COLUMN_NAME"),
            tableName
        ));

        if (!existingColumns.containsAll(requiredColumns)) {
            throw new IllegalStateException("Oracle table structure missing required columns: " + tableName + ", current=" + existingColumns);
        }
    }

    private void validateObject(String objectName, String objectType) {
        Integer count = jdbcTemplate.queryForObject(
            """
                SELECT COUNT(1)
                FROM USER_OBJECTS
                WHERE OBJECT_NAME = ?
                  AND OBJECT_TYPE = ?
                  AND STATUS = 'VALID'
                """,
            Integer.class,
            objectName,
            objectType
        );
        if (count == null || count == 0) {
            throw new IllegalStateException("Oracle object missing or invalid: " + objectType + " " + objectName);
        }
    }

    private void validateIndex(String indexName) {
        String tablespaceName = jdbcTemplate.query(
            """
                SELECT TABLESPACE_NAME
                FROM USER_INDEXES
                WHERE INDEX_NAME = ?
                  AND STATUS = 'VALID'
                """,
            ps -> ps.setString(1, indexName),
            rs -> rs.next() ? rs.getString("TABLESPACE_NAME") : null
        );
        if (tablespaceName == null || tablespaceName.isBlank()) {
            throw new IllegalStateException("Oracle index missing or invalid: " + indexName);
        }
        if (hasText(expectedIndexTablespace) && !expectedIndexTablespace.equalsIgnoreCase(tablespaceName)) {
            throw new IllegalStateException(
                "Oracle index tablespace mismatch: " + indexName + ", current=" + tablespaceName + ", expected=" + expectedIndexTablespace
            );
        }
    }

    private void validateConstraint(String constraintName, String constraintType) {
        Integer count = jdbcTemplate.queryForObject(
            """
                SELECT COUNT(1)
                FROM USER_CONSTRAINTS
                WHERE CONSTRAINT_NAME = ?
                  AND CONSTRAINT_TYPE = ?
                """,
            Integer.class,
            constraintName,
            constraintType
        );
        if (count == null || count == 0) {
            throw new IllegalStateException("Oracle constraint missing: " + constraintType + " " + constraintName);
        }
    }

    private void validateProductAvailableQuantityFunction() {
        Long sampleProductId = jdbcTemplate.query(
            """
                SELECT MIN(PRODUCT_ID) AS PRODUCT_ID
                FROM PRODUCT
                """,
            rs -> rs.next() ? rs.getLong("PRODUCT_ID") : null
        );
        if (sampleProductId == null || sampleProductId == 0L) {
            return;
        }

        Integer availableQuantity = jdbcTemplate.queryForObject(
            "SELECT FN_PRODUCT_AVAILABLE_QTY(?) FROM DUAL",
            Integer.class,
            sampleProductId
        );
        if (availableQuantity == null || availableQuantity < 0) {
            throw new IllegalStateException(
                "Oracle function FN_PRODUCT_AVAILABLE_QTY returned invalid result: productId=" + sampleProductId
                    + ", availableQuantity=" + availableQuantity
            );
        }
    }

    private void validateSchemaUser() {
        String currentSchemaUser = jdbcTemplate.queryForObject("SELECT USER FROM DUAL", String.class);
        if (!hasText(currentSchemaUser)) {
            throw new IllegalStateException("Unable to resolve current Oracle schema user");
        }
        if (enforceNonSystemUser && ("SYSTEM".equalsIgnoreCase(currentSchemaUser) || "SYS".equalsIgnoreCase(currentSchemaUser))) {
            throw new IllegalStateException("Application must not connect with privileged Oracle account: " + currentSchemaUser);
        }
        if (hasText(expectedSchemaUser) && !expectedSchemaUser.equalsIgnoreCase(currentSchemaUser)) {
            throw new IllegalStateException(
                "Oracle schema user mismatch: current=" + currentSchemaUser + ", expected=" + expectedSchemaUser
            );
        }
    }

    private void validateDefaultTablespace() {
        if (!hasText(expectedDefaultTablespace)) {
            return;
        }
        String defaultTablespace = jdbcTemplate.query(
            """
                SELECT DEFAULT_TABLESPACE
                FROM USER_USERS
                """,
            rs -> rs.next() ? rs.getString("DEFAULT_TABLESPACE") : null
        );
        if (!expectedDefaultTablespace.equalsIgnoreCase(defaultTablespace)) {
            throw new IllegalStateException(
                "Oracle default tablespace mismatch: current=" + defaultTablespace + ", expected=" + expectedDefaultTablespace
            );
        }
    }

    private void validateLobTablespace(String tableName, String columnName) {
        if (!hasText(expectedLobTablespace)) {
            return;
        }
        String lobTablespace = jdbcTemplate.query(
            """
                SELECT TABLESPACE_NAME
                FROM USER_LOBS
                WHERE TABLE_NAME = ?
                  AND COLUMN_NAME = ?
                """,
            ps -> {
                ps.setString(1, tableName);
                ps.setString(2, columnName);
            },
            rs -> rs.next() ? rs.getString("TABLESPACE_NAME") : null
        );
        if (!expectedLobTablespace.equalsIgnoreCase(lobTablespace)) {
            throw new IllegalStateException(
                "Oracle LOB tablespace mismatch: " + tableName + "." + columnName + ", current=" + lobTablespace
                    + ", expected=" + expectedLobTablespace
            );
        }
    }

    private void validateNormalIndexTablespaceLayout() {
        if (!hasText(expectedIndexTablespace)) {
            return;
        }

        List<String> misplacedIndexes = jdbcTemplate.query(
            """
                SELECT INDEX_NAME
                FROM USER_INDEXES
                WHERE INDEX_TYPE = 'NORMAL'
                  AND NVL(TABLESPACE_NAME, '<<NULL>>') <> ?
                ORDER BY INDEX_NAME
                """,
            (rs, rowNum) -> rs.getString("INDEX_NAME"),
            expectedIndexTablespace
        );

        if (!misplacedIndexes.isEmpty()) {
            throw new IllegalStateException(
                "Oracle normal indexes are not all stored in expected tablespace " + expectedIndexTablespace + ": " + misplacedIndexes
            );
        }
    }

    private void validateMaterializedView(String viewName) {
        Integer count = jdbcTemplate.queryForObject(
            """
                SELECT COUNT(1)
                FROM USER_MVIEWS
                WHERE MVIEW_NAME = ?
                """,
            Integer.class,
            viewName
        );
        if (count == null || count == 0) {
            throw new IllegalStateException("Oracle materialized view missing: " + viewName);
        }
    }

    private void validateMaterializedViewColumns(String viewName, Set<String> requiredColumns) {
        Set<String> existingColumns = Set.copyOf(jdbcTemplate.query(
            """
                SELECT COLUMN_NAME
                FROM USER_TAB_COLUMNS
                WHERE TABLE_NAME = ?
                """,
            (rs, rowNum) -> rs.getString("COLUMN_NAME"),
            viewName
        ));
        if (!existingColumns.containsAll(requiredColumns)) {
            throw new IllegalStateException("Oracle materialized view columns missing: " + viewName + ", current=" + existingColumns);
        }
    }

    private void validateSchedulerJob(String jobName) {
        Integer count = jdbcTemplate.queryForObject(
            """
                SELECT COUNT(1)
                FROM USER_SCHEDULER_JOBS
                WHERE JOB_NAME = ?
                """,
            Integer.class,
            jobName
        );
        if (count == null || count == 0) {
            throw new IllegalStateException("Oracle scheduler job missing: " + jobName);
        }
    }

    private void validateUsers(List<String> usernames) {
        List<String> existingUsers = jdbcTemplate.query(
            """
                SELECT USERNAME
                FROM ALL_USERS
                WHERE USERNAME IN (?, ?, ?, ?)
                """,
            (rs, rowNum) -> rs.getString("USERNAME"),
            usernames.get(0),
            usernames.get(1),
            usernames.get(2),
            usernames.get(3)
        );
        if (!existingUsers.containsAll(usernames)) {
            throw new IllegalStateException("Oracle security users missing: expected=" + usernames + ", current=" + existingUsers);
        }
    }

    private void validateGrantedPrivilege(String grantee, String objectName, String privilege) {
        Integer count = jdbcTemplate.queryForObject(
            """
                SELECT COUNT(1)
                FROM USER_TAB_PRIVS_MADE
                WHERE GRANTEE = ?
                  AND TABLE_NAME = ?
                  AND PRIVILEGE = ?
                """,
            Integer.class,
            grantee,
            objectName,
            privilege
        );
        if (count == null || count == 0) {
            throw new IllegalStateException(
                "Oracle object privilege missing: grantee=" + grantee + ", object=" + objectName + ", privilege=" + privilege
            );
        }
    }

    private record ConstraintExpectation(String name, String type) {
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
