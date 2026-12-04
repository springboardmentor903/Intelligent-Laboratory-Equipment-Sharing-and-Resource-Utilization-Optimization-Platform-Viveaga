package com.labresource.platform.service;

import com.labresource.platform.dto.SignedDownloadLinkDTO;
import com.labresource.platform.dto.StoredFileDTO;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.*;
import com.labresource.platform.security.JwtService;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.*;

@Service
public class FileStorageService {

    public static final long MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L;
    public static final long SIGNED_LINK_TTL_SECONDS = 600L; // 10 minutes

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "png", "jpg", "jpeg");
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "application/pdf",
            "image/png",
            "image/jpeg",
            "image/jpg"
    );

    private final Path storageRoot;
    private final StoredFileRepository storedFileRepository;
    private final EquipmentRepository equipmentRepository;
    private final WorkOrderRepository workOrderRepository;
    private final CalibrationRecordRepository calibrationRecordRepository;
    private final UserRepository userRepository;
    private final DocumentRepository documentRepository;
    private final JwtService jwtService;
    private final ZoneId platformTimeZone;

    public FileStorageService(
            @Value("${app.storage.dir:uploads}") String storageDir,
            StoredFileRepository storedFileRepository,
            EquipmentRepository equipmentRepository,
            WorkOrderRepository workOrderRepository,
            CalibrationRecordRepository calibrationRecordRepository,
            UserRepository userRepository,
            DocumentRepository documentRepository,
            JwtService jwtService,
            ZoneId platformTimeZone) {

        this.storageRoot = Paths.get(storageDir).toAbsolutePath().normalize();
        this.storedFileRepository = storedFileRepository;
        this.equipmentRepository = equipmentRepository;
        this.workOrderRepository = workOrderRepository;
        this.calibrationRecordRepository = calibrationRecordRepository;
        this.userRepository = userRepository;
        this.documentRepository = documentRepository;
        this.jwtService = jwtService;
        this.platformTimeZone = platformTimeZone;

        try {
            Files.createDirectories(this.storageRoot);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not initialize file storage directory", ex);
        }
    }

    @Transactional
    public StoredFileDTO uploadFile(
            MultipartFile file,
            FileCategory category,
            Long equipmentId,
            Long workOrderId,
            Long calibrationRecordId,
            Long uploaderId) {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file cannot be empty");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("File size exceeds maximum limit of 10 MB");
        }
        if (category == null) {
            throw new IllegalArgumentException("File category is required");
        }

        User uploader = getUser(uploaderId);
        validateUploadPermission(uploader, category);

        Equipment equipment = null;
        if (equipmentId != null) {
            equipment = equipmentRepository.findById(equipmentId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Equipment not found"));
            validateSameInstitution(uploader, equipment);
        }

        WorkOrder workOrder = null;
        if (workOrderId != null) {
            workOrder = workOrderRepository.findDetailedById(workOrderId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Work order not found"));
            validateSameInstitution(uploader, workOrder.getEquipment());
            if (uploader.getRole() == Role.LAB_TECHNICIAN
                    && (workOrder.getAssignedTechnician() == null
                    || !workOrder.getAssignedTechnician().getId().equals(uploader.getId()))) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Technicians can only upload files to work orders assigned to them");
            }
            if (equipment == null) {
                equipment = workOrder.getEquipment();
            }
        }

        CalibrationRecord calibrationRecord = null;
        if (calibrationRecordId != null) {
            calibrationRecord = calibrationRecordRepository.findById(calibrationRecordId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Calibration record not found"));
            validateSameInstitution(uploader, calibrationRecord.getEquipment());
            if (equipment == null) {
                equipment = calibrationRecord.getEquipment();
            }
        }

        if (equipment == null) {
            throw new IllegalArgumentException(
                    "Equipment ID or Work Order ID is required when uploading a file");
        }

        String sanitizedFilename = sanitizeFilename(file.getOriginalFilename());
        String extension = extractExtension(sanitizedFilename);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("Only PDF, PNG, and JPEG files are supported");
        }

        String detectedContentType = validateAndDetectMagicBytes(file, extension);

        String storageKey = UUID.randomUUID() + "." + extension;
        Path targetPath = resolveSafeStoragePath(storageKey);

        try (InputStream inputStream = file.getInputStream()) {
            Files.copy(inputStream, targetPath, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Failed to store uploaded file",
                    ex
            );
        }

        try {
            StoredFile entity = new StoredFile();
            entity.setStorageKey(storageKey);
            entity.setOriginalFilename(sanitizedFilename);
            entity.setContentType(detectedContentType);
            entity.setFileSizeBytes(file.getSize());
            entity.setCategory(category);
            entity.setInstitution(equipment.getDepartment().getInstitution());
            entity.setEquipment(equipment);
            entity.setWorkOrder(workOrder);
            entity.setCalibrationRecord(calibrationRecord);
            entity.setUploadedBy(uploader);

            StoredFile saved = storedFileRepository.save(entity);

            if (category == FileCategory.EQUIPMENT_MANUAL
                    || category == FileCategory.EQUIPMENT_DOCUMENT) {
                Document doc = new Document();
                doc.setName(sanitizedFilename);
                doc.setEquipment(equipment);
                doc.setStoredFile(saved);
                doc.setCategory(category);
                doc.setContentType(detectedContentType);
                doc.setFileSizeBytes(file.getSize());
                doc.setUploadedBy(uploader);
                doc.setFileUrl("/api/files/" + saved.getId() + "/download-link");
                documentRepository.save(doc);
            }

            return toDTO(saved);
        } catch (RuntimeException ex) {
            try {
                Files.deleteIfExists(targetPath);
            } catch (IOException ignored) {
            }
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public List<StoredFileDTO> getFilesForEquipment(Long equipmentId, Long userId) {
        User user = getUser(userId);
        if (user.getRole() == Role.SYSTEM_ADMINISTRATOR) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "System Administrators are not permitted to access equipment maintenance or calibration files");
        }
        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Equipment not found"));
        validateSameInstitution(user, equipment);

        return storedFileRepository.findByEquipment_IdOrderByCreatedAtDesc(equipmentId)
                .stream()
                .filter(f -> canUserReadFile(user, f))
                .map(this::toDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<StoredFileDTO> getFilesForWorkOrder(Long workOrderId, Long userId) {
        User user = getUser(userId);
        WorkOrder workOrder = workOrderRepository.findDetailedById(workOrderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Work order not found"));
        validateSameInstitution(user, workOrder.getEquipment());

        if (user.getRole() == Role.SYSTEM_ADMINISTRATOR) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "System Administrators do not have Maintenance access");
        }

        if (user.getRole() == Role.LAB_TECHNICIAN
                && (workOrder.getAssignedTechnician() == null
                || !workOrder.getAssignedTechnician().getId().equals(user.getId()))) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can only view files for work orders assigned to you");
        }

        return storedFileRepository.findByWorkOrder_IdOrderByCreatedAtDesc(workOrderId)
                .stream()
                .filter(f -> canUserReadFile(user, f))
                .map(this::toDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public SignedDownloadLinkDTO generateDownloadLink(Long fileId, Long userId) {
        User user = getUser(userId);
        StoredFile storedFile = storedFileRepository.findDetailedById(fileId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "File not found"));

        validateReadPermission(user, storedFile);
        ensurePhysicalFileExists(storedFile);

        String token = jwtService.generateSignedFileToken(
                storedFile.getId(),
                user.getId(),
                SIGNED_LINK_TTL_SECONDS
        );

        SignedDownloadLinkDTO dto = new SignedDownloadLinkDTO();
        dto.setFileId(storedFile.getId());
        dto.setDownloadUrl("/api/files/download?token=" + token);
        dto.setFileName(storedFile.getOriginalFilename());
        dto.setContentType(storedFile.getContentType());
        dto.setFileSizeBytes(storedFile.getFileSizeBytes());
        dto.setExpiresInSeconds(SIGNED_LINK_TTL_SECONDS);
        dto.setExpiresAt(LocalDateTime.now(platformTimeZone).plusSeconds(SIGNED_LINK_TTL_SECONDS));
        return dto;
    }

    @Transactional(readOnly = true)
    public DownloadableFile loadFileBySignedToken(String token) {
        if (token == null || token.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Download token is required");
        }

        Claims claims;
        try {
            claims = jwtService.parseSignedFileToken(token);
        } catch (ExpiredJwtException ex) {
            throw new ResponseStatusException(
                    HttpStatus.GONE,
                    "Download link has expired. Please request a fresh download link.");
        } catch (JwtException | IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid download link");
        }

        Number fileIdNum = claims.get("fileId", Number.class);
        Number userIdNum = claims.get("userId", Number.class);
        if (fileIdNum == null || userIdNum == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid download link payload");
        }

        StoredFile storedFile = storedFileRepository.findDetailedById(fileIdNum.longValue())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found"));
        User user = getUser(userIdNum.longValue());

        validateReadPermission(user, storedFile);
        Path path = ensurePhysicalFileExists(storedFile);

        try {
            Resource resource = new UrlResource(path.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Stored file is missing");
            }
            return new DownloadableFile(storedFile, resource);
        } catch (MalformedURLException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to read stored file", ex);
        }
    }

    @Transactional
    public void deleteFile(Long fileId, Long userId) {
        User user = getUser(userId);
        StoredFile storedFile = storedFileRepository.findDetailedById(fileId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found"));

        if (user.getRole() == Role.SYSTEM_ADMINISTRATOR) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }

        if (user.getInstitution() == null
                || !user.getInstitution().getId().equals(storedFile.getInstitution().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied across institutions");
        }

        boolean isManagerOrAdmin = user.getRole() == Role.LAB_MANAGER
                || user.getRole() == Role.INSTITUTION_ADMINISTRATOR;
        boolean isOwnerUploader = storedFile.getUploadedBy().getId().equals(user.getId())
                && user.getRole() == Role.LAB_TECHNICIAN;

        if (!isManagerOrAdmin && !isOwnerUploader) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not authorized to delete this file");
        }

        List<Document> docs = documentRepository.findByStoredFile_Id(fileId);
        if (!docs.isEmpty()) {
            documentRepository.deleteAll(docs);
        }

        Path path = resolveSafeStoragePath(storedFile.getStorageKey());
        storedFileRepository.delete(storedFile);
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
        }
    }

    private Path ensurePhysicalFileExists(StoredFile storedFile) {
        Path path = resolveSafeStoragePath(storedFile.getStorageKey());
        if (!Files.exists(path) || !Files.isReadable(path)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "File content is missing from storage");
        }
        return path;
    }

    private Path resolveSafeStoragePath(String storageKey) {
        Path resolved = storageRoot.resolve(storageKey).normalize();
        if (!resolved.startsWith(storageRoot)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid storage path");
        }
        return resolved;
    }

    private String sanitizeFilename(String rawFilename) {
        String name = rawFilename == null ? "file" : Paths.get(rawFilename).getFileName().toString();
        name = name.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (name.isBlank() || name.startsWith(".")) {
            name = "file_" + name;
        }
        if (name.length() > 200) {
            name = name.substring(name.length() - 200);
        }
        return name;
    }

    private String extractExtension(String filename) {
        int idx = filename.lastIndexOf('.');
        if (idx < 0 || idx == filename.length() - 1) {
            return "";
        }
        return filename.substring(idx + 1).toLowerCase(Locale.ROOT);
    }

    private String validateAndDetectMagicBytes(MultipartFile file, String extension) {
        String declaredMime = file.getContentType() == null
                ? ""
                : file.getContentType().toLowerCase(Locale.ROOT);

        if (!declaredMime.isBlank() && !ALLOWED_MIME_TYPES.contains(declaredMime)) {
            throw new IllegalArgumentException("Unsupported MIME type. Allowed: PDF, PNG, JPEG");
        }

        byte[] header = new byte[8];
        int bytesRead;
        try (InputStream is = file.getInputStream()) {
            bytesRead = is.read(header);
        } catch (IOException ex) {
            throw new IllegalArgumentException("Unable to inspect uploaded file content");
        }

        if (bytesRead < 3) {
            throw new IllegalArgumentException("Invalid or corrupted file content");
        }

        boolean isPdf = bytesRead >= 5
                && header[0] == '%' && header[1] == 'P' && header[2] == 'D' && header[3] == 'F' && header[4] == '-';
        boolean isPng = bytesRead >= 8
                && (header[0] & 0xFF) == 0x89
                && header[1] == 'P' && header[2] == 'N' && header[3] == 'G'
                && header[4] == 0x0D && header[5] == 0x0A && header[6] == 0x1A && header[7] == 0x0A;
        boolean isJpeg = (header[0] & 0xFF) == 0xFF
                && (header[1] & 0xFF) == 0xD8
                && (header[2] & 0xFF) == 0xFF;

        if ("pdf".equals(extension) && isPdf) {
            return "application/pdf";
        }
        if ("png".equals(extension) && isPng) {
            return "image/png";
        }
        if (("jpg".equals(extension) || "jpeg".equals(extension)) && isJpeg) {
            return "image/jpeg";
        }

        throw new IllegalArgumentException(
                "File content does not match the allowed PDF, PNG, or JPEG format");
    }

    private void validateUploadPermission(User user, FileCategory category) {
        Role role = user.getRole();
        if (role == Role.SYSTEM_ADMINISTRATOR) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "System Administrators are not permitted to upload equipment maintenance or calibration files");
        }
        if (category == FileCategory.CALIBRATION_CERTIFICATE
                || category == FileCategory.MAINTENANCE_REPORT) {
            if (role != Role.LAB_TECHNICIAN && role != Role.LAB_MANAGER) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Only Lab Technicians and Lab Managers can upload calibration certificates or maintenance reports");
            }
        } else {
            if (role != Role.LAB_MANAGER
                    && role != Role.LAB_TECHNICIAN
                    && role != Role.INSTITUTION_ADMINISTRATOR) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Only authorized staff can upload equipment documents");
            }
        }
    }

    private void validateReadPermission(User user, StoredFile file) {
        if (!canUserReadFile(user, file)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to access this file");
        }
    }

    private boolean canUserReadFile(User user, StoredFile file) {
        if (user.getInstitution() == null || file.getInstitution() == null) {
            return false;
        }
        if (!user.getInstitution().getId().equals(file.getInstitution().getId())) {
            return false;
        }
        if (user.getRole() == Role.SYSTEM_ADMINISTRATOR) {
            return false;
        }
        if (file.getCategory() == FileCategory.MAINTENANCE_REPORT) {
            return user.getRole() == Role.LAB_MANAGER
                    || user.getRole() == Role.INSTITUTION_ADMINISTRATOR
                    || user.getRole() == Role.LAB_TECHNICIAN
                    || user.getRole() == Role.DEPARTMENT_HEAD;
        }
        return true;
    }

    private void validateSameInstitution(User user, Equipment equipment) {
        if (user.getInstitution() == null
                || equipment.getDepartment() == null
                || equipment.getDepartment().getInstitution() == null
                || !user.getInstitution().getId().equals(
                        equipment.getDepartment().getInstitution().getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot access files for equipment outside your institution");
        }
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "User not found"));
    }

    public StoredFileDTO toDTO(StoredFile file) {
        StoredFileDTO dto = new StoredFileDTO();
        dto.setId(file.getId());
        dto.setOriginalFilename(file.getOriginalFilename());
        dto.setContentType(file.getContentType());
        dto.setFileSizeBytes(file.getFileSizeBytes());
        dto.setCategory(file.getCategory());
        if (file.getEquipment() != null) {
            dto.setEquipmentId(file.getEquipment().getId());
            dto.setEquipmentName(file.getEquipment().getName());
        }
        if (file.getWorkOrder() != null) {
            dto.setWorkOrderId(file.getWorkOrder().getId());
        }
        if (file.getCalibrationRecord() != null) {
            dto.setCalibrationRecordId(file.getCalibrationRecord().getId());
        }
        if (file.getUploadedBy() != null) {
            dto.setUploadedById(file.getUploadedBy().getId());
            dto.setUploadedByName(file.getUploadedBy().getFullName());
        }
        if (file.getCreatedAt() != null) {
            dto.setCreatedAt(file.getCreatedAt().atZone(ZoneOffset.UTC)
                    .withZoneSameInstant(platformTimeZone)
                    .toLocalDateTime());
        }
        return dto;
    }

    public record DownloadableFile(StoredFile metadata, Resource resource) {
    }
}
