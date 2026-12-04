package com.labresource.platform.service;

import com.labresource.platform.dto.UserProfileDTO;
import com.labresource.platform.dto.UserProfileUpdateDTO;
import com.labresource.platform.entity.NotificationPreference;
import com.labresource.platform.entity.User;
import com.labresource.platform.repository.NotificationPreferenceRepository;
import com.labresource.platform.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.regex.Pattern;

@Service
public class ProfileService {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+?[0-9\\s\\-()]{7,30}$");

    private final UserRepository userRepository;
    private final NotificationPreferenceRepository preferenceRepository;

    public ProfileService(
            UserRepository userRepository,
            NotificationPreferenceRepository preferenceRepository) {
        this.userRepository = userRepository;
        this.preferenceRepository = preferenceRepository;
    }

    @Transactional(readOnly = true)
    public UserProfileDTO getProfile(String email) {
        User user = getAuthenticatedUser(email);
        return toDTO(user);
    }

    @Transactional
    public UserProfileDTO updateProfile(String email, UserProfileUpdateDTO dto) {
        User user = getAuthenticatedUser(email);

        if (dto.getFullName() != null) {
            String trimmedName = dto.getFullName().trim();
            if (trimmedName.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Full name cannot be blank");
            }
            user.setFullName(trimmedName);
        }

        if (dto.getPhoneNumber() != null) {
            String trimmedPhone = dto.getPhoneNumber().trim();
            if (trimmedPhone.isEmpty()) {
                user.setPhoneNumber(null);
                NotificationPreference pref = preferenceRepository.findByUser_Id(user.getId()).orElse(null);
                if (pref != null && pref.isSmsEnabled()) {
                    pref.setSmsEnabled(false);
                    preferenceRepository.save(pref);
                }
            } else {
                String digitsOnly = trimmedPhone.replaceAll("\\D", "");
                if (!PHONE_PATTERN.matcher(trimmedPhone).matches()
                        || digitsOnly.length() < 7
                        || digitsOnly.length() > 15) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Please enter a valid phone number (7 to 15 digits)"
                    );
                }
                user.setPhoneNumber(trimmedPhone);
            }
        }

        User saved = userRepository.save(user);
        return toDTO(saved);
    }

    private UserProfileDTO toDTO(User user) {
        UserProfileDTO dto = new UserProfileDTO();
        dto.setId(user.getId());
        dto.setFullName(user.getFullName());
        dto.setEmail(user.getEmail());
        dto.setRole(user.getRole() != null ? user.getRole().name() : null);
        dto.setPhoneNumber(user.getPhoneNumber());
        if (user.getInstitution() != null) {
            dto.setInstitutionId(user.getInstitution().getId());
            dto.setInstitutionName(user.getInstitution().getName());
        }
        if (user.getDepartment() != null) {
            dto.setDepartmentId(user.getDepartment().getId());
            dto.setDepartmentName(user.getDepartment().getName());
        }
        return dto;
    }

    private User getAuthenticatedUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
    }
}
