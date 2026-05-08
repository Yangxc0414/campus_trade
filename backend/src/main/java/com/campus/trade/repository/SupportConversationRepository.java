package com.campus.trade.repository;

import com.campus.trade.model.SupportConversation;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SupportConversationRepository extends JpaRepository<SupportConversation, Long> {

    @EntityGraph(attributePaths = {"user", "lastSender"})
    List<SupportConversation> findAllByOrderByLastMessageTimeDescConversationIdDesc();

    @EntityGraph(attributePaths = {"user", "lastSender"})
    List<SupportConversation> findByUserUserIdOrderByLastMessageTimeDescConversationIdDesc(Long userId);

    @EntityGraph(attributePaths = {"user", "lastSender"})
    Optional<SupportConversation> findByUserUserId(Long userId);

    @EntityGraph(attributePaths = {"user", "lastSender"})
    Optional<SupportConversation> findByConversationId(Long conversationId);
}
