package com.labresource.platform.service;

import com.labresource.platform.dto.NotificationDeviceDTO;
import com.labresource.platform.dto.NotificationDeviceRegisterDTO;
import com.labresource.platform.entity.NotificationDevice;
import com.labresource.platform.entity.User;
import com.labresource.platform.repository.NotificationDeviceRepository;
import com.labresource.platform.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;

@Service
public class NotificationDeviceService {

    private final NotificationDeviceRepository deviceRepository;
    private final UserRepository userRepository;
    private final ZoneId platformTimeZone;

    public NotificationDeviceService(
            NotificationDeviceRepository deviceRepository,
            UserRepository userRepository,
            ZoneId platformTimeZone) {
        this.deviceRepository = deviceRepository;
        this.userRepository = userRepository;
        this.platformTimeZone = platformTimeZone;
    }

    @Transactional(readOnly = true)
    public List<NotificationDeviceDTO> listMyDevices(String email) {
        User user = getAuthenticatedUser(email);
        return deviceRepository.findByUser_IdOrderByLastUsedAtDesc(user.getId())
                .stream()
                .map(this::toDTO)
                .toList();
    }

    @Transactional
    public NotificationDeviceDTO registerDevice(String email, NotificationDeviceRegisterDTO dto) {
        User user = getAuthenticatedUser(email);
        String token = dto.getDeviceToken() != null ? dto.getDeviceToken().trim() : "";
        if (token.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Device token is required");
        }

        String platform = (dto.getPlatform() == null || dto.getPlatform().isBlank())
                ? "WEB"
                : dto.getPlatform().trim().toUpperCase(Locale.ROOT);

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        NotificationDevice device = deviceRepository.findByDeviceToken(token)
                .orElseGet(NotificationDevice::new);

        device.setUser(user);
        device.setDeviceToken(token);
        device.setPlatform(platform);
        device.setLastUsedAt(now);

        NotificationDevice saved = deviceRepository.save(device);
        return toDTO(saved);
    }

    @Transactional
    public void removeDevice(String email, Long deviceId) {
        User user = getAuthenticatedUser(email);
        NotificationDevice existing = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Registered notification device not found"));

        if (!existing.getUser().getId().equals(user.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "You cannot remove another user's registered device");
        }

        deviceRepository.delete(existing);
    }

    @Transactional
    public void removeDeviceByToken(String email, String deviceToken) {
        User user = getAuthenticatedUser(email);
        if (deviceToken == null || deviceToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Device token is required");
        }
        deviceRepository.findByUser_IdAndDeviceToken(user.getId(), deviceToken.trim())
                .ifPresent(deviceRepository::delete);
    }

    private NotificationDeviceDTO toDTO(NotificationDevice device) {
        NotificationDeviceDTO dto = new NotificationDeviceDTO();
        dto.setId(device.getId());
        dto.setPlatform(device.getPlatform());
        dto.setTokenPreview(maskToken(device.getDeviceToken()));
        dto.setLastUsedAt(toPlatformTime(device.getLastUsedAt()));
        dto.setCreatedAt(toPlatformTime(device.getCreatedAt()));
        return dto;
    }

    private String maskToken(String token) {
        if (token == null || token.length() <= 12) {
            return "registered";
        }
        return token.substring(0, 6) + "..." + token.substring(token.length() - 6);
    }

    private LocalDateTime toPlatformTime(LocalDateTime utcTime) {
        if (utcTime == null) {
            return null;
        }
        return utcTime.atZone(ZoneOffset.UTC)
                .withZoneSameInstant(platformTimeZone)
                .toLocalDateTime();
    }

    private User getAuthenticatedUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
    }
}
