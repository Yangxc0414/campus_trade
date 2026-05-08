package com.campus.trade.repository;

import com.campus.trade.model.SupportMessage;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SupportMessageRepository extends JpaRepository<SupportMessage, Long> {

    @EntityGraph(attributePaths = {"sender"})
    @Query("""
        SELECT m
        FROM SupportMessage m
        WHERE m.conversation.conversationId = :conversationId
        ORDER BY m.createTime ASC, m.messageId ASC
        """)
    List<SupportMessage> findConversationMessages(@Param("conversationId") Long conversationId);
}
