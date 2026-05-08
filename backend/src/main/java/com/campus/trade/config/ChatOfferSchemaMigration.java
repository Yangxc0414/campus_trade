package com.campus.trade.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Order(1)
@RequiredArgsConstructor
public class ChatOfferSchemaMigration implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        addColumnIfMissing("CHAT_MESSAGE", "OFFER_PRODUCT_ID", "NUMBER(19)");
        addColumnIfMissing("CHAT_MESSAGE", "OFFER_PRODUCT_NAME", "VARCHAR2(100 CHAR)");
        backfillLegacyOfferProducts();
    }

    private void addColumnIfMissing(String tableName, String columnName, String columnDefinition) {
        Integer count = jdbcTemplate.queryForObject(
            """
                SELECT COUNT(1)
                FROM USER_TAB_COLUMNS
                WHERE TABLE_NAME = ?
                  AND COLUMN_NAME = ?
                """,
            Integer.class,
            tableName,
            columnName
        );
        if (count != null && count > 0) {
            return;
        }
        jdbcTemplate.execute("ALTER TABLE " + tableName + " ADD (" + columnName + " " + columnDefinition + ")");
    }

    private void backfillLegacyOfferProducts() {
        jdbcTemplate.update(
            """
                UPDATE CHAT_MESSAGE m
                SET OFFER_PRODUCT_ID = (
                    SELECT c.PRODUCT_ID
                    FROM CHAT_CONVERSATION c
                    WHERE c.CONVERSATION_ID = m.CONVERSATION_ID
                )
                WHERE m.MESSAGE_TYPE = 'OFFER_CARD'
                  AND m.OFFER_PRICE IS NOT NULL
                  AND m.OFFER_PRODUCT_ID IS NULL
            """
        );

        jdbcTemplate.update(
            """
                UPDATE CHAT_MESSAGE m
                SET OFFER_PRODUCT_NAME = (
                    SELECT p.PRODUCT_NAME
                    FROM CHAT_CONVERSATION c
                    JOIN PRODUCT p ON p.PRODUCT_ID = c.PRODUCT_ID
                    WHERE c.CONVERSATION_ID = m.CONVERSATION_ID
                )
                WHERE m.MESSAGE_TYPE = 'OFFER_CARD'
                  AND m.OFFER_PRICE IS NOT NULL
                  AND m.OFFER_PRODUCT_NAME IS NULL
            """
        );
    }
}
