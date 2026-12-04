package com.labresource.platform.controller;

import com.labresource.platform.dto.StoredFileDTO;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.DocumentRepository;
import com.labresource.platform.repository.EquipmentRepository;
import com.labresource.platform.repository.UserRepository;
import com.labresource.platform.service.FileStorageService;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/equipment/{equipmentId}/documents")
public class DocumentController {

    private final DocumentRepository documentRepository;
    private final EquipmentRepository equipmentRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;

    public DocumentController(
            DocumentRepository documentRepository,
            EquipmentRepository equipmentRepository,
            UserRepository userRepository,
            FileStorageService fileStorageService) {
        this.documentRepository = documentRepository;
        this.equipmentRepository = equipmentRepository;
        this.userRepository = userRepository;
        this.fileStorageService = fileStorageService;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<StoredFileDTO> getDocuments(
            @PathVariable Long equipmentId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Equipment not found with ID: " + equipmentId));
        validateSameInstitution(user, equipment);

        return fileStorageService.getFilesForEquipment(equipmentId, user.getId());
    }

    @DeleteMapping("/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void deleteDocument(
            @PathVariable Long equipmentId,
            @PathVariable Long documentId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Equipment not found with ID: " + equipmentId));
        validateSameInstitution(user, equipment);

        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Document not found with ID: " + documentId));

        if (!document.getEquipment().getId().equals(equipmentId)) {
            throw new IllegalArgumentException("Document does not belong to this equipment");
        }

        if (document.getStoredFile() != null) {
            fileStorageService.deleteFile(document.getStoredFile().getId(), user.getId());
        } else {
            documentRepository.delete(document);
        }
    }

    private void validateSameInstitution(User user, Equipment equipment) {
        if (user.getInstitution() == null
                || equipment.getDepartment() == null
                || equipment.getDepartment().getInstitution() == null
                || !user.getInstitution().getId().equals(
                        equipment.getDepartment().getInstitution().getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot access documents for equipment outside your institution");
        }
    }

    private User getAuthenticatedUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "User is not authenticated");
        }
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
    }
}
