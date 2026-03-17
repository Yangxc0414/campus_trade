package com.campus.trade.repository;

import com.campus.trade.model.Report;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ReportRepository extends JpaRepository<Report, Long> {

    @Query("""
        SELECT r
        FROM Report r
        JOIN FETCH r.reporter
        JOIN FETCH r.product p
        JOIN FETCH p.seller
        ORDER BY r.reportTime DESC
        """)
    List<Report> findAllDetailed();

    long countByStatus(String status);
}
