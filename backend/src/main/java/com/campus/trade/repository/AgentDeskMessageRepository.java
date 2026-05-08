package com.campus.trade.repository;

import com.campus.trade.model.AgentDeskMessage;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AgentDeskMessageRepository extends JpaRepository<AgentDeskMessage, Long> {

    @EntityGraph(attributePaths = {"sender"})
    @Query("""
        SELECT m
        FROM AgentDeskMessage m
        WHERE m.session.sessionId = :sessionId
        ORDER BY m.createTime ASC, m.messageId ASC
        """)
    List<AgentDeskMessage> findSessionMessages(@Param("sessionId") Long sessionId);
}
