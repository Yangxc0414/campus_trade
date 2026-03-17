package com.campus.trade.service;

import com.campus.trade.dto.AdminDtos;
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
}
