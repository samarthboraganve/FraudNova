package com.fraudnova.notification.repository;

import com.fraudnova.notification.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    boolean existsBySourceEventId(String sourceEventId);

    @Query("select n from Notification n where (n.recipientUserId = :uid or n.recipientRole in :roles)")
    Page<Notification> findVisible(@Param("uid") Long uid, @Param("roles") Collection<String> roles, Pageable pageable);

    @Query("select n from Notification n where (n.recipientUserId = :uid or n.recipientRole in :roles) and not exists (select 1 from NotificationRead r where r.id.notificationId = n.id and r.id.userId = :uid)")
    Page<Notification> findVisibleUnread(@Param("uid") Long uid, @Param("roles") Collection<String> roles, Pageable pageable);

    @Query("select count(n) from Notification n where (n.recipientUserId = :uid or n.recipientRole in :roles) and not exists (select 1 from NotificationRead r where r.id.notificationId = n.id and r.id.userId = :uid)")
    long countUnread(@Param("uid") Long uid, @Param("roles") Collection<String> roles);

    @Query("select n.id from Notification n where (n.recipientUserId = :uid or n.recipientRole in :roles) and not exists (select 1 from NotificationRead r where r.id.notificationId = n.id and r.id.userId = :uid)")
    List<Long> findUnreadIds(@Param("uid") Long uid, @Param("roles") Collection<String> roles);
}
