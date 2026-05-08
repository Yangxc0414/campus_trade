package com.campus.trade.repository;

import com.campus.trade.model.AgentDeskSession;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AgentDeskSessionRepository extends JpaRepository<AgentDeskSession, Long> {

    @EntityGraph(attributePaths = {"owner"})
    List<AgentDeskSession> findByOwnerUserIdOrderByLastMessageTimeDescSessionIdDesc(Long ownerId);

    @EntityGraph(attributePaths = {"owner"})
    Optional<AgentDeskSession> findBySessionIdAndOwnerUserId(Long sessionId, Long ownerId);
}
