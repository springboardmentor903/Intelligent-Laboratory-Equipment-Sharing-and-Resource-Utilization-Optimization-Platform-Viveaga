package com.labresource.platform.controller;

import com.labresource.platform.dto.UserProfileDTO;
import com.labresource.platform.dto.UserProfileUpdateDTO;
import com.labresource.platform.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    public ResponseEntity<UserProfileDTO> getMyProfile(Authentication authentication) {
        return ResponseEntity.ok(profileService.getProfile(authentication.getName()));
    }

    @PutMapping
    public ResponseEntity<UserProfileDTO> updateMyProfile(
            @Valid @RequestBody UserProfileUpdateDTO dto,
            Authentication authentication) {
        return ResponseEntity.ok(profileService.updateProfile(authentication.getName(), dto));
    }
}
