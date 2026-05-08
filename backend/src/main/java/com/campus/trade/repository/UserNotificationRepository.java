package com.campus.trade.repository;

import com.campus.trade.model.UserNotification;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserNotificationRepository extends JpaRepository<UserNotification, Long> {

    @EntityGraph(attributePaths = {"user"})
    List<UserNotification> findByUserUserIdOrderByCreateTimeDescNotificationIdDesc(Long userId);

    @EntityGraph(attributePaths = {"user"})
    Optional<UserNotification> findByNotificationId(Long notificationId);

    long countByUserUserIdAndReadStatus(Long userId, Integer readStatus);

    @Modifying
    @Query("""
        UPDATE UserNotification n
        SET n.readStatus = 1,
            n.readTime = CURRENT_TIMESTAMP
        WHERE n.user.userId = :userId
          AND n.readStatus = 0
        """)
    int markAllRead(@Param("userId") Long userId);
}
