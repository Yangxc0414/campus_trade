package com.campus.trade.repository;

import com.campus.trade.model.ChatConversation;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatConversationRepository extends JpaRepository<ChatConversation, Long> {

    long countByProductProductId(Long productId);

    @EntityGraph(attributePaths = {"product", "product.category", "buyer", "seller", "lastSender"})
    List<ChatConversation> findAllByProductProductId(Long productId);

    @EntityGraph(attributePaths = {"product", "product.category", "buyer", "seller", "lastSender"})
    @Query("""
        SELECT c
        FROM ChatConversation c
        WHERE c.buyer.userId = :userId
           OR c.seller.userId = :userId
        ORDER BY c.lastMessageTime DESC, c.conversationId DESC
        """)
    List<ChatConversation> findForUser(@Param("userId") Long userId);

    @EntityGraph(attributePaths = {"product", "product.category", "buyer", "seller", "lastSender"})
    Optional<ChatConversation> findByConversationId(Long conversationId);

    @EntityGraph(attributePaths = {"product", "product.category", "buyer", "seller", "lastSender"})
    @Query("""
        SELECT c
        FROM ChatConversation c
        WHERE c.product.productId = :productId
          AND c.buyer.userId = :buyerId
          AND c.seller.userId = :sellerId
        ORDER BY c.createTime ASC
        """)
    List<ChatConversation> findByProductAndParticipants(@Param("productId") Long productId,
                                                        @Param("buyerId") Long buyerId,
                                                        @Param("sellerId") Long sellerId);
}
