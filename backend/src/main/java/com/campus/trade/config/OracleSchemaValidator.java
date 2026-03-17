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

    @Override
    public void run(ApplicationArguments args) {
        if (!validationEnabled) {
            return;
        }

        Map<String, Set<String>> requiredTableColumns = Map.ofEntries(
            Map.entry("USER_INFO", Set.of("USER_ID", "USERNAME", "PASSWORD", "EMAIL", "PHONE", "REGISTER_TIME", "ROLE")),
            Map.entry("CATEGORY", Set.of("CATEGORY_ID", "CATEGORY_NAME")),
            Map.entry("PRODUCT", Set.of("PRODUCT_ID", "PRODUCT_NAME", "DESCRIPTION", "PRICE", "SELLER_ID", "CATEGORY_ID",
                "STATUS", "CREATE_TIME", "PRODUCT_IMAGE", "IMAGE_TYPE", "AUDIT_COMMENT")),
            Map.entry("ORDERS", Set.of("ORDER_ID", "BUYER_ID", "ORDER_TIME", "TOTAL_PRICE", "ORDER_STATUS")),
            Map.entry("ORDER_ITEM", Set.of("ITEM_ID", "ORDER_ID", "PRODUCT_ID", "QUANTITY", "PRICE")),
            Map.entry("REVIEW", Set.of("REVIEW_ID", "USER_ID", "PRODUCT_ID", "RATING", "COMMENT_TEXT", "REVIEW_TIME")),
            Map.entry("REPORT", Set.of("REPORT_ID", "REPORTER_ID", "PRODUCT_ID", "REASON", "REPORT_TIME", "STATUS",
                "PROCESSED_NOTE", "PROCESSED_TIME")),
            Map.entry("USER_SESSION", Set.of("SESSION_ID", "USER_ID", "TOKEN", "LOGIN_TIME", "EXPIRE_TIME", "STATUS",
                "LOGOUT_TIME", "REVOKE_REASON", "CLIENT_INFO", "IP_ADDRESS")),
            Map.entry("PRODUCT_AUDIT_LOG", Set.of("LOG_ID", "PRODUCT_ID", "OPERATOR_ID", "ACTION_TYPE", "PREVIOUS_STATUS",
                "NEW_STATUS", "COMMENT_TEXT", "CREATE_TIME")),
            Map.entry("ORDER_STATUS_LOG", Set.of("LOG_ID", "ORDER_ID", "OPERATOR_ID", "ACTION_TYPE", "PREVIOUS_STATUS",
                "NEW_STATUS", "NOTE_TEXT", "CREATE_TIME")),
            Map.entry("SYSTEM_NOTICE", Set.of("NOTICE_ID", "TITLE", "CONTENT", "NOTICE_TYPE", "NOTICE_STATUS", "PINNED",
                "CREATED_BY", "CREATED_TIME", "UPDATED_TIME"))
        );

        List<String> requiredSequences = List.of(
            "USER_SEQ", "CATEGORY_SEQ", "PRODUCT_SEQ", "ORDER_SEQ", "ORDER_ITEM_SEQ", "REVIEW_SEQ", "REPORT_SEQ",
            "SESSION_SEQ", "PRODUCT_AUDIT_LOG_SEQ", "ORDER_STATUS_LOG_SEQ", "NOTICE_SEQ"
        );
        List<String> requiredIndexes = List.of(
            "IDX_PRODUCT_NAME", "IDX_PRODUCT_STATUS", "IDX_ORDER_BUYER", "IDX_ORDER_STATUS", "IDX_REPORT_STATUS",
            "IDX_SESSION_USER", "IDX_SESSION_STATUS", "IDX_PRODUCT_AUDIT_PRODUCT", "IDX_ORDER_LOG_ORDER",
            "IDX_NOTICE_STATUS"
        );
        List<String> requiredTriggers = List.of(
            "TRG_USER_INFO_ID", "TRG_CATEGORY_ID", "TRG_PRODUCT_ID", "TRG_ORDERS_ID",
            "TRG_ORDER_ITEM_ID", "TRG_REVIEW_ID", "TRG_REPORT_ID", "TRG_PRODUCT_SOLD",
            "TRG_SESSION_ID", "TRG_PRODUCT_AUDIT_LOG_ID", "TRG_ORDER_STATUS_LOG_ID", "TRG_NOTICE_ID"
        );

        requiredTableColumns.forEach(this::validateTableColumns);
        requiredSequences.forEach(sequence -> validateObject(sequence, "SEQUENCE"));
        requiredIndexes.forEach(this::validateIndex);
        requiredTriggers.forEach(trigger -> validateObject(trigger, "TRIGGER"));
        validateObject("HOT_PRODUCTS", "VIEW");
        validateObject("USER_TOTAL_TRADE", "PROCEDURE");
        validateTableColumns("HOT_PRODUCTS", Set.of("PRODUCT_ID", "PRODUCT_NAME", "SALES"));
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
            throw new IllegalStateException("Oracle表结构缺失: " + tableName + "，当前列=" + existingColumns);
        }
    }

    private void validateObject(String objectName, String objectType) {
        Integer count = jdbcTemplate.queryForObject(
            """
                SELECT COUNT(1)
                FROM USER_OBJECTS
                WHERE OBJECT_NAME = ?
                  AND OBJECT_TYPE = ?
                """,
            Integer.class,
            objectName,
            objectType
        );
        if (count == null || count == 0) {
            throw new IllegalStateException("Oracle对象缺失: " + objectType + " " + objectName);
        }
    }

    private void validateIndex(String indexName) {
        Integer count = jdbcTemplate.queryForObject(
            """
                SELECT COUNT(1)
                FROM USER_INDEXES
                WHERE INDEX_NAME = ?
                """,
            Integer.class,
            indexName
        );
        if (count == null || count == 0) {
            throw new IllegalStateException("Oracle索引缺失: " + indexName);
        }
    }
}
