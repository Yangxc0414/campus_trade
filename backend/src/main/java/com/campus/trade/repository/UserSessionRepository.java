package com.campus.trade.repository;

import com.campus.trade.model.UserSession;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserSessionRepository extends JpaRepository<UserSession, Long> {

    @EntityGraph(attributePaths = {"user"})
    Optional<UserSession> findByToken(String token);

    @EntityGraph(attributePaths = {"user"})
    List<UserSession> findByUserUserIdOrderByLoginTimeDesc(Long userId);
}
