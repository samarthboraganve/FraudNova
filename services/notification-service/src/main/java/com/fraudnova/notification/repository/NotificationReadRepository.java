package com.fraudnova.notification.repository;

import com.fraudnova.notification.entity.NotificationRead;
import com.fraudnova.notification.entity.NotificationReadId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface NotificationReadRepository extends JpaRepository<NotificationRead, NotificationReadId> {

    @Query("select r.id.notificationId from NotificationRead r where r.id.userId = :uid and r.id.notificationId in :ids")
    List<Long> findReadIds(@Param("uid") Long uid, @Param("ids") Collection<Long> ids);
}
