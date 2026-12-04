package com.labresource.platform.controller;

import com.labresource.platform.dto.NotificationPreferenceDTO;
import com.labresource.platform.dto.NotificationPreferenceUpdateDTO;
import com.labresource.platform.service.NotificationPreferenceService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notification-preferences")
public class NotificationPreferenceController {

    private final NotificationPreferenceService preferenceService;

    public NotificationPreferenceController(NotificationPreferenceService preferenceService) {
        this.preferenceService = preferenceService;
    }

    @GetMapping
    public ResponseEntity<NotificationPreferenceDTO> getMyPreferences(Authentication authentication) {
        return ResponseEntity.ok(preferenceService.getMyPreferences(authentication.getName()));
    }

    @PutMapping
    public ResponseEntity<NotificationPreferenceDTO> updateMyPreferences(
            @Valid @RequestBody NotificationPreferenceUpdateDTO dto,
            Authentication authentication) {
        return ResponseEntity.ok(preferenceService.updateMyPreferences(authentication.getName(), dto));
    }
}
