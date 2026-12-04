package com.labresource.platform.repository;

import com.labresource.platform.entity.NotificationDevice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationDeviceRepository extends JpaRepository<NotificationDevice, Long> {

    List<NotificationDevice> findByUser_IdOrderByLastUsedAtDesc(Long userId);

    Optional<NotificationDevice> findByDeviceToken(String deviceToken);

    Optional<NotificationDevice> findByIdAndUser_Id(Long id, Long userId);

    Optional<NotificationDevice> findByUser_IdAndDeviceToken(Long userId, String deviceToken);
}
