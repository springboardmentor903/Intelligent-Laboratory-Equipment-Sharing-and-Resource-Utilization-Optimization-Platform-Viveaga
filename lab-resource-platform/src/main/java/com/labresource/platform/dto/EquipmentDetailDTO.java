
package com.labresource.platform.dto;

import com.labresource.platform.entity.Equipment;
import com.labresource.platform.entity.EquipmentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;

public class EquipmentDetailDTO {

    private Long id;
    private String name;
    private String model;
    private String manufacturer;
    private String serialNumber;
    private String assetTag;
    private String location;
    private LocalDate purchaseDate;
    private BigDecimal purchaseCost;
    private BigDecimal hourlyCost;
    private EquipmentStatus status;
    private String categoryName;
    private Long departmentId;
    private String departmentName;
    private String institutionName;
    private List<String> tags;
    private String calibrationStatus;

    private Long activeMaintenanceWorkOrderId;
    private String activeMaintenanceWorkOrderNumber;
    private String activeMaintenanceTitle;
    private LocalDateTime activeMaintenanceStartAt;
    private LocalDateTime activeMaintenanceExpectedEndAt;
    private Long activeMaintenanceTechnicianId;
    private String activeMaintenanceTechnicianName;

    public static EquipmentDetailDTO fromEntity(Equipment equipment) {
        EquipmentDetailDTO dto = new EquipmentDetailDTO();

        dto.id = equipment.getId();
        dto.name = equipment.getName();
        dto.model = equipment.getModel();
        dto.manufacturer = equipment.getManufacturer();
        dto.serialNumber = equipment.getSerialNumber();
        dto.assetTag = equipment.getAssetTag();
        dto.location = equipment.getLocation();
        dto.purchaseDate = equipment.getPurchaseDate();
        dto.purchaseCost = equipment.getPurchaseCost();
        dto.hourlyCost = equipment.getHourlyCost();
        dto.status = equipment.getStatus();


        if (equipment.getCategory() != null) {
            dto.categoryName = equipment.getCategory().getName();
        }

        if (equipment.getDepartment() != null) {
            dto.departmentId = equipment.getDepartment().getId();
            dto.departmentName = equipment.getDepartment().getName();

            if (equipment.getDepartment().getInstitution() != null) {
                dto.institutionName =
                        equipment.getDepartment()
                                .getInstitution()
                                .getName();
            }
        }

        dto.tags = equipment.getTags() == null
                ? List.of()
                : equipment.getTags().stream()
                .map(tag -> tag.getName())
                .toList();

        if (equipment.getCalibrationRecords() == null
                || equipment.getCalibrationRecords().isEmpty()) {
            dto.calibrationStatus = "NONE";
        } else {
            LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));

            LocalDate nextDueDate = equipment.getCalibrationRecords()
                    .stream()
                    .max(Comparator
                            .comparing(
                                    com.labresource.platform.entity.CalibrationRecord::getCalibrationDate,
                                    Comparator.nullsFirst(Comparator.naturalOrder()))
                            .thenComparing(
                                    com.labresource.platform.entity.CalibrationRecord::getId,
                                    Comparator.nullsFirst(Comparator.naturalOrder())))
                    .map(com.labresource.platform.entity.CalibrationRecord::getNextDueDate)
                    .orElse(null);

            if (nextDueDate == null) {
                dto.calibrationStatus = "NONE";
            } else if (nextDueDate.isBefore(today)) {
                dto.calibrationStatus = "EXPIRED";
            } else if (!nextDueDate.isAfter(today.plusDays(30))) {
                dto.calibrationStatus = "DUE_SOON";
            } else {
                dto.calibrationStatus = "VALID";
            }
        }

        dto.tags = equipment.getTags() == null
                ? List.of()
                : equipment.getTags().stream()
                .map(tag -> tag.getName())
                .toList();

        return dto;

    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getModel() { return model; }
    public String getManufacturer() { return manufacturer; }
    public String getSerialNumber() { return serialNumber; }
    public String getAssetTag() { return assetTag; }
    public String getLocation() { return location; }
    public LocalDate getPurchaseDate() { return purchaseDate; }
    public BigDecimal getPurchaseCost() { return purchaseCost; }
    public BigDecimal getHourlyCost() { return hourlyCost; }
    public EquipmentStatus getStatus() { return status; }
    public String getCategoryName() { return categoryName; }
    public Long getDepartmentId() { return departmentId; }
    public String getDepartmentName() { return departmentName; }
    public String getInstitutionName() { return institutionName; }
    public List<String> getTags() { return tags; }
    public String getCalibrationStatus() {
        return calibrationStatus;
    }

    public Long getActiveMaintenanceWorkOrderId() {
        return activeMaintenanceWorkOrderId;
    }

    public void setActiveMaintenanceWorkOrderId(Long activeMaintenanceWorkOrderId) {
        this.activeMaintenanceWorkOrderId = activeMaintenanceWorkOrderId;
    }

    public String getActiveMaintenanceWorkOrderNumber() {
        return activeMaintenanceWorkOrderNumber;
    }

    public void setActiveMaintenanceWorkOrderNumber(String activeMaintenanceWorkOrderNumber) {
        this.activeMaintenanceWorkOrderNumber = activeMaintenanceWorkOrderNumber;
    }

    public String getActiveMaintenanceTitle() {
        return activeMaintenanceTitle;
    }

    public void setActiveMaintenanceTitle(String activeMaintenanceTitle) {
        this.activeMaintenanceTitle = activeMaintenanceTitle;
    }

    public LocalDateTime getActiveMaintenanceStartAt() {
        return activeMaintenanceStartAt;
    }

    public void setActiveMaintenanceStartAt(LocalDateTime activeMaintenanceStartAt) {
        this.activeMaintenanceStartAt = activeMaintenanceStartAt;
    }

    public LocalDateTime getActiveMaintenanceExpectedEndAt() {
        return activeMaintenanceExpectedEndAt;
    }

    public void setActiveMaintenanceExpectedEndAt(LocalDateTime activeMaintenanceExpectedEndAt) {
        this.activeMaintenanceExpectedEndAt = activeMaintenanceExpectedEndAt;
    }

    public Long getActiveMaintenanceTechnicianId() {
        return activeMaintenanceTechnicianId;
    }

    public void setActiveMaintenanceTechnicianId(Long activeMaintenanceTechnicianId) {
        this.activeMaintenanceTechnicianId = activeMaintenanceTechnicianId;
    }

    public String getActiveMaintenanceTechnicianName() {
        return activeMaintenanceTechnicianName;
    }

    public void setActiveMaintenanceTechnicianName(String activeMaintenanceTechnicianName) {
        this.activeMaintenanceTechnicianName = activeMaintenanceTechnicianName;
    }
}
