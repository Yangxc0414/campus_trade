package com.campus.trade.repository;

import com.campus.trade.model.SystemNotice;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SystemNoticeRepository extends JpaRepository<SystemNotice, Long> {

    @EntityGraph(attributePaths = {"createdBy"})
    List<SystemNotice> findByNoticeStatusOrderByPinnedDescCreatedTimeDesc(String noticeStatus);

    @EntityGraph(attributePaths = {"createdBy"})
    List<SystemNotice> findAllByOrderByPinnedDescCreatedTimeDesc();
}
