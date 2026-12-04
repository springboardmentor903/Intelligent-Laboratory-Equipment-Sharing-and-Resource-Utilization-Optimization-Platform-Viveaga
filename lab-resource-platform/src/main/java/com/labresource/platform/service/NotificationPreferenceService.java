package com.labresource.platform.service;

import com.labresource.platform.dto.NotificationPreferenceDTO;
import com.labresource.platform.dto.NotificationPreferenceUpdateDTO;
import com.labresource.platform.entity.NotificationPreference;
import com.labresource.platform.entity.User;
import com.labresource.platform.repository.NotificationPreferenceRepository;
import com.labresource.platform.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

@Service
public class NotificationPreferenceService {

    private final NotificationPreferenceRepository preferenceRepository;
    private final UserRepository userRepository;
    private final ZoneId platformTimeZone;

    public NotificationPreferenceService(
            NotificationPreferenceRepository preferenceRepository,
            UserRepository userRepository,
            ZoneId platformTimeZone) {
        this.preferenceRepository = preferenceRepository;
        this.userRepository = userRepository;
        this.platformTimeZone = platformTimeZone;
    }

    @Transactional
    public NotificationPreferenceDTO getMyPreferences(String email) {
        User user = getAuthenticatedUser(email);
        NotificationPreference preference = getOrCreatePreference(user);
        return toDTO(preference, user);
    }

    @Transactional
    public NotificationPreferenceDTO updateMyPreferences(
            String email,
            NotificationPreferenceUpdateDTO dto) {

        User user = getAuthenticatedUser(email);

        if (Boolean.FALSE.equals(dto.getInAppEnabled())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "In-app notifications are mandatory and cannot be disabled"
            );
        }

        boolean wantSms = Boolean.TRUE.equals(dto.getSmsEnabled());
        boolean hasPhone = user.getPhoneNumber() != null && !user.getPhoneNumber().isBlank();
        if (wantSms && !hasPhone) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "SMS notifications cannot be enabled until a phone number is registered in your profile"
            );
        }

        NotificationPreference preference = getOrCreatePreference(user);
        preference.setInAppEnabled(true);
        preference.setEmailEnabled(Boolean.TRUE.equals(dto.getEmailEnabled()));
        preference.setSmsEnabled(wantSms);
        preference.setPushEnabled(Boolean.TRUE.equals(dto.getPushEnabled()));

        NotificationPreference saved = preferenceRepository.save(preference);
        return toDTO(saved, user);
    }

    @Transactional
    public NotificationPreference getOrCreatePreference(User user) {
        return preferenceRepository.findByUser_Id(user.getId())
                .orElseGet(() -> {
                    NotificationPreference pref = new NotificationPreference();
                    pref.setUser(user);
                    pref.setInAppEnabled(true);
                    pref.setEmailEnabled(true);
                    pref.setSmsEnabled(false);
                    pref.setPushEnabled(false);
                    try {
                        return preferenceRepository.saveAndFlush(pref);
                    } catch (DataIntegrityViolationException ex) {
                        return preferenceRepository.findByUser_Id(user.getId())
                                .orElseThrow(() -> ex);
                    }
                });
    }

    private NotificationPreferenceDTO toDTO(NotificationPreference pref, User user) {
        NotificationPreferenceDTO dto = new NotificationPreferenceDTO();
        dto.setId(pref.getId());
        dto.setInAppEnabled(true);
        dto.setEmailEnabled(pref.isEmailEnabled());
        dto.setSmsEnabled(pref.isSmsEnabled());
        dto.setPushEnabled(pref.isPushEnabled());

        String phone = user.getPhoneNumber();
        boolean hasPhone = phone != null && !phone.isBlank();
        dto.setPhoneNumberRegistered(hasPhone);
        dto.setMaskedPhoneNumber(maskPhoneNumber(phone));
        dto.setUpdatedAt(toPlatformTime(pref.getUpdatedAt()));
        return dto;
    }

    private String maskPhoneNumber(String phone) {
        if (phone == null || phone.isBlank()) {
            return null;
        }
        String trimmed = phone.trim();
        if (trimmed.length() <= 4) {
            return "****";
        }
        return "*".repeat(Math.max(4, trimmed.length() - 4))
                + trimmed.substring(trimmed.length() - 4);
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
