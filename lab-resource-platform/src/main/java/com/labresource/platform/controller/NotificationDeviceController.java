package com.labresource.platform.controller;

import com.labresource.platform.dto.NotificationDeviceDTO;
import com.labresource.platform.dto.NotificationDeviceRegisterDTO;
import com.labresource.platform.service.NotificationDeviceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notification-devices")
public class NotificationDeviceController {

    private final NotificationDeviceService deviceService;

    public NotificationDeviceController(NotificationDeviceService deviceService) {
        this.deviceService = deviceService;
    }

    @GetMapping
    public ResponseEntity<List<NotificationDeviceDTO>> listMyDevices(Authentication authentication) {
        return ResponseEntity.ok(deviceService.listMyDevices(authentication.getName()));
    }

    @PostMapping("/register")
    public ResponseEntity<NotificationDeviceDTO> registerDevice(
            @Valid @RequestBody NotificationDeviceRegisterDTO dto,
            Authentication authentication) {
        NotificationDeviceDTO saved = deviceService.registerDevice(authentication.getName(), dto);
        return ResponseEntity.status(HttpStatus.OK).body(saved);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> removeDevice(
            @PathVariable Long id,
            Authentication authentication) {
        deviceService.removeDevice(authentication.getName(), id);
        return ResponseEntity.ok(Map.of("message", "Device unregistered successfully"));
    }

    @DeleteMapping("/token")
    public ResponseEntity<Map<String, String>> removeDeviceByQueryToken(
            @RequestParam String deviceToken,
            Authentication authentication) {
        deviceService.removeDeviceByToken(authentication.getName(), deviceToken);
        return ResponseEntity.ok(Map.of("message", "Device token removed successfully"));
    }

    @PostMapping("/unregister")
    public ResponseEntity<Map<String, String>> unregisterByTokenBody(
            @RequestBody Map<String, String> payload,
            Authentication authentication) {
        deviceService.removeDeviceByToken(authentication.getName(), payload.get("deviceToken"));
        return ResponseEntity.ok(Map.of("message", "Device token removed successfully"));
    }
}
