package com.LesMiserables.OneDrop.notification;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findTop30ByUser_EmailIgnoreCaseOrderByIdDesc(String email);

    long countByUser_EmailIgnoreCaseAndSeenFalse(String email);

    @Modifying
    @Query("update Notification n set n.seen = true where n.id <= :upTo and n.user.id = :userId")
    int markSeen(@Param("userId") Long userId, @Param("upTo") Long upTo);
}
