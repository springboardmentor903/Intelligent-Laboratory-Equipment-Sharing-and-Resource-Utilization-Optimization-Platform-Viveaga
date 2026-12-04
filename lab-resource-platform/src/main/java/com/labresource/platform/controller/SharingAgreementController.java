package com.labresource.platform.controller;

import com.labresource.platform.dto.SharingAgreementDTO;
import com.labresource.platform.service.SharingAgreementService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/sharing")
public class SharingAgreementController {

    private final SharingAgreementService agreementService;

    public SharingAgreementController(SharingAgreementService agreementService) {
        this.agreementService = agreementService;
    }

    @GetMapping("/agreements")
    public ResponseEntity<List<SharingAgreementDTO>> getMyInstitutionAgreements(Authentication authentication) {
        return ResponseEntity.ok(agreementService.getMyInstitutionAgreements(authentication.getName()));
    }

    @PutMapping("/agreements/{id}/revoke")
    public ResponseEntity<SharingAgreementDTO> revokeAgreement(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> payload,
            Authentication authentication) {
        String reason = payload != null ? payload.get("reason") : null;
        return ResponseEntity.ok(agreementService.revokeAgreement(id, authentication.getName(), reason));
    }

    @PutMapping("/grants/{id}/revoke")
    public ResponseEntity<SharingAgreementDTO> revokeGrant(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> payload,
            Authentication authentication) {
        String reason = payload != null ? payload.get("reason") : null;
        return ResponseEntity.ok(agreementService.revokeAccessGrant(id, authentication.getName(), reason));
    }
}
