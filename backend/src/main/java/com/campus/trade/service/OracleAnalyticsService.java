package com.campus.trade.service;

import com.campus.trade.dto.AdminDtos;
import com.campus.trade.dto.DatabaseDtos;
import java.math.BigDecimal;
import java.sql.Types;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlOutParameter;
import org.springframework.jdbc.core.SqlParameter;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.SimpleJdbcCall;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OracleAnalyticsService {

    private final JdbcTemplate jdbcTemplate;
    private final DataSource dataSource;

    public List<AdminDtos.RankingItem> hotProductsFromView() {
        return jdbcTemplate.query(
            """
                SELECT PRODUCT_ID, PRODUCT_NAME, SALES
                FROM HOT_PRODUCTS
                ORDER BY SALES DESC, PRODUCT_ID DESC
                """,
            (rs, rowNum) -> new AdminDtos.RankingItem(
                rs.getLong("PRODUCT_ID"),
                rs.getString("PRODUCT_NAME"),
                null,
                rs.getLong("SALES")
            )
        );
    }

    public BigDecimal userTotalTradeAmount(Long userId) {
        SimpleJdbcCall jdbcCall = new SimpleJdbcCall(dataSource)
            .withProcedureName("user_total_trade")
            .withoutProcedureColumnMetaDataAccess()
            .declareParameters(
                new SqlParameter("uid", Types.NUMERIC),
                new SqlOutParameter("total", Types.NUMERIC)
            );

        Map<String, Object> result = jdbcCall.execute(new MapSqlParameterSource().addValue("uid", userId));
        Object total = result.get("total");
        if (total == null) {
            return BigDecimal.ZERO;
        }
        if (total instanceof BigDecimal bigDecimal) {
            return bigDecimal;
        }
        return new BigDecimal(total.toString());
    }

    public Integer productAvailableQuantity(Long productId) {
        if (productId == null) {
            return null;
        }
        return jdbcTemplate.queryForObject(
            "SELECT FN_PRODUCT_AVAILABLE_QTY(?) FROM DUAL",
            Integer.class,
            productId
        );
    }

    public List<AdminDtos.RankingItem> userTradeRankingFromSnapshot() {
        return jdbcTemplate.query(
            """
                SELECT USER_ID, USERNAME, TOTAL_TRADE_AMOUNT
                FROM MV_USER_TRADE_SNAPSHOT
                ORDER BY TOTAL_TRADE_AMOUNT DESC, USER_ID ASC
                """,
            (rs, rowNum) -> new AdminDtos.RankingItem(
                rs.getLong("USER_ID"),
                rs.getString("USERNAME"),
                rs.getBigDecimal("TOTAL_TRADE_AMOUNT"),
                null
            )
        );
    }

    public List<DatabaseDtos.SnapshotRow> tradeSnapshotPreview() {
        return jdbcTemplate.query(
            """
                SELECT *
                FROM (
                    SELECT USER_ID,
                           USERNAME,
                           TOTAL_TRADE_AMOUNT,
                           BUYER_ORDER_COUNT,
                           COMPLETED_ORDER_COUNT,
                           SELLER_ORDER_COUNT,
                           PUBLISHED_PRODUCT_COUNT
                    FROM MV_USER_TRADE_SNAPSHOT
                    ORDER BY TOTAL_TRADE_AMOUNT DESC, USER_ID ASC
                )
                WHERE ROWNUM <= 5
                """,
            (rs, rowNum) -> new DatabaseDtos.SnapshotRow(
                rs.getLong("USER_ID"),
                rs.getString("USERNAME"),
                rs.getBigDecimal("TOTAL_TRADE_AMOUNT"),
                rs.getLong("BUYER_ORDER_COUNT"),
                rs.getLong("COMPLETED_ORDER_COUNT"),
                rs.getLong("SELLER_ORDER_COUNT"),
                rs.getLong("PUBLISHED_PRODUCT_COUNT")
            )
        );
    }

    public int tradeSnapshotRowCount() {
        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(1) FROM MV_USER_TRADE_SNAPSHOT",
            Integer.class
        );
        return count == null ? 0 : count;
    }

    @Transactional
    public void refreshTradeSnapshot() {
        jdbcTemplate.execute("BEGIN REFRESH_USER_TRADE_SNAPSHOT; END;");
    }
}
