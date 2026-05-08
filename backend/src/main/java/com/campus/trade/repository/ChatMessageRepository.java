package com.campus.trade.repository;

import com.campus.trade.model.ChatMessage;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    @EntityGraph(attributePaths = {"sender"})
    @Query("""
        SELECT m
        FROM ChatMessage m
        WHERE m.conversation.conversationId = :conversationId
        ORDER BY m.createTime ASC, m.messageId ASC
        """)
    List<ChatMessage> findConversationMessages(@Param("conversationId") Long conversationId);

    @EntityGraph(attributePaths = {"sender", "conversation", "conversation.product", "conversation.product.category", "conversation.buyer", "conversation.seller"})
    Optional<ChatMessage> findByMessageId(Long messageId);

    @EntityGraph(attributePaths = {"sender"})
    @Query("""
        SELECT m
        FROM ChatMessage m
        WHERE m.conversation.conversationId = :conversationId
          AND m.messageType = :messageType
          AND m.offerStatus = :offerStatus
        ORDER BY m.createTime DESC, m.messageId DESC
        """)
    List<ChatMessage> findConversationOfferMessages(@Param("conversationId") Long conversationId,
                                                    @Param("messageType") String messageType,
                                                    @Param("offerStatus") String offerStatus);

    @Modifying
    @Query("""
        DELETE FROM ChatMessage m
        WHERE m.conversation.conversationId IN :conversationIds
        """)
    void deleteByConversationIds(@Param("conversationIds") Collection<Long> conversationIds);
}
