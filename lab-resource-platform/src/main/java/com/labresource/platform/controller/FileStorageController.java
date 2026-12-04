package com.labresource.platform.controller;

import com.labresource.platform.dto.SignedDownloadLinkDTO;
import com.labresource.platform.dto.StoredFileDTO;
import com.labresource.platform.entity.FileCategory;
import com.labresource.platform.entity.User;
import com.labresource.platform.repository.UserRepository;
import com.labresource.platform.service.FileStorageService;

import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/files")
public class FileStorageController {

    private final FileStorageService fileStorageService;
    private final UserRepository userRepository;

    public FileStorageController(
            FileStorageService fileStorageService,
            UserRepository userRepository) {
        this.fileStorageService = fileStorageService;
        this.userRepository = userRepository;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<StoredFileDTO> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam("category") FileCategory category,
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(required = false) Long workOrderId,
            @RequestParam(required = false) Long calibrationRecordId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        StoredFileDTO saved = fileStorageService.uploadFile(
                file,
                category,
                equipmentId,
                workOrderId,
                calibrationRecordId,
                user.getId()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @GetMapping("/equipment/{equipmentId}")
    public ResponseEntity<List<StoredFileDTO>> getEquipmentFiles(
            @PathVariable Long equipmentId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(
                fileStorageService.getFilesForEquipment(equipmentId, user.getId())
        );
    }

    @GetMapping("/work-order/{workOrderId}")
    public ResponseEntity<List<StoredFileDTO>> getWorkOrderFiles(
            @PathVariable Long workOrderId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(
                fileStorageService.getFilesForWorkOrder(workOrderId, user.getId())
        );
    }

    @GetMapping("/{fileId}/download-link")
    public ResponseEntity<SignedDownloadLinkDTO> getSignedDownloadLink(
            @PathVariable Long fileId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(
                fileStorageService.generateDownloadLink(fileId, user.getId())
        );
    }

    @GetMapping("/download")
    public ResponseEntity<Resource> downloadWithSignedToken(
            @RequestParam("token") String token,
            @RequestParam(defaultValue = "false") boolean download) {

        FileStorageService.DownloadableFile file =
                fileStorageService.loadFileBySignedToken(token);

        ContentDisposition disposition = (download
                ? ContentDisposition.attachment()
                : ContentDisposition.inline())
                .filename(file.metadata().getOriginalFilename(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.metadata().getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store, private")
                .body(file.resource());
    }

    @DeleteMapping("/{fileId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteFile(
            @PathVariable Long fileId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        fileStorageService.deleteFile(fileId, user.getId());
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
