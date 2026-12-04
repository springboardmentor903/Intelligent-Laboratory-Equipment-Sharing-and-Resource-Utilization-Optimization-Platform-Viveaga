package com.labresource.platform.dto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class MaintenanceImpactPreviewDTO {

    private Long workOrderId;
    private Long equipmentId;
    private String equipmentName;
    private LocalDateTime startAt;
    private LocalDateTime expectedEndAt;

    private boolean hasActiveBookingConflict;
    private int activeBookingConflictCount;

    private List<MaintenanceAffectedBookingDTO> affectedBookings = new ArrayList<>();
    private int affectedWaitlistOffersCount;
    private List<WaitlistResponseDTO> affectedWaitlistOffers = new ArrayList<>();

    public Long getWorkOrderId() {
        return workOrderId;
    }

    public void setWorkOrderId(Long workOrderId) {
        this.workOrderId = workOrderId;
    }

    public Long getEquipmentId() {
        return equipmentId;
    }

    public void setEquipmentId(Long equipmentId) {
        this.equipmentId = equipmentId;
    }

    public String getEquipmentName() {
        return equipmentName;
    }

    public void setEquipmentName(String equipmentName) {
        this.equipmentName = equipmentName;
    }

    public LocalDateTime getStartAt() {
        return startAt;
    }

    public void setStartAt(LocalDateTime startAt) {
        this.startAt = startAt;
    }

    public LocalDateTime getExpectedEndAt() {
        return expectedEndAt;
    }

    public void setExpectedEndAt(LocalDateTime expectedEndAt) {
        this.expectedEndAt = expectedEndAt;
    }

    public boolean isHasActiveBookingConflict() {
        return hasActiveBookingConflict;
    }

    public void setHasActiveBookingConflict(boolean hasActiveBookingConflict) {
        this.hasActiveBookingConflict = hasActiveBookingConflict;
    }

    public int getActiveBookingConflictCount() {
        return activeBookingConflictCount;
    }

    public void setActiveBookingConflictCount(int activeBookingConflictCount) {
        this.activeBookingConflictCount = activeBookingConflictCount;
    }

    public List<MaintenanceAffectedBookingDTO> getAffectedBookings() {
        return affectedBookings;
    }

    public void setAffectedBookings(List<MaintenanceAffectedBookingDTO> affectedBookings) {
        this.affectedBookings = affectedBookings;
    }

    public int getAffectedWaitlistOffersCount() {
        return affectedWaitlistOffersCount;
    }

    public void setAffectedWaitlistOffersCount(int affectedWaitlistOffersCount) {
        this.affectedWaitlistOffersCount = affectedWaitlistOffersCount;
    }

    public List<WaitlistResponseDTO> getAffectedWaitlistOffers() {
        return affectedWaitlistOffers;
    }

    public void setAffectedWaitlistOffers(List<WaitlistResponseDTO> affectedWaitlistOffers) {
        this.affectedWaitlistOffers = affectedWaitlistOffers;
    }
}
