
package com.labresource.platform.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Entity
@Table(
        name = "bookings",
        indexes = {
                @Index(
                        name = "idx_booking_equipment_time",
                        columnList = "equipment_id, start_time, end_time"
                ),
                @Index(
                        name = "idx_booking_user",
                        columnList = "user_id"
                ),
                @Index(
                        name = "idx_booking_recurring_series",
                        columnList = "recurring_series_id"
                )
        }
)
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalDateTime endTime;

    @Column(nullable = false, length = 500)
    private String purpose;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private BookingStatus status = BookingStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "usage_mode", nullable = false, length = 20)
    private UsageMode usageMode = UsageMode.EXCLUSIVE;

    @Column(name = "recurring_series_id", length = 36)
    private String recurringSeriesId;

    // Reason for cancellation, including maintenance-related cancellation.
    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    // External equipment sharing agreement.
    // Null for normal bookings.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sharing_id")
    private EquipmentSharing sharing;

    @Column(nullable = false)
    private LocalDateTime createdAt =
            LocalDateTime.now(ZoneOffset.UTC);

    public Booking() {
    }

    public Long getId() {
        return id;
    }

    public Equipment getEquipment() {
        return equipment;
    }

    public void setEquipment(Equipment equipment) {
        this.equipment = equipment;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = purpose;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public void setStatus(BookingStatus status) {
        this.status = status;
    }

    public UsageMode getUsageMode() {
        return usageMode;
    }

    public void setUsageMode(UsageMode usageMode) {
        this.usageMode = usageMode;
    }

    public String getRecurringSeriesId() {
        return recurringSeriesId;
    }

    public void setRecurringSeriesId(String recurringSeriesId) {
        this.recurringSeriesId = recurringSeriesId;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason;
    }

    public EquipmentSharing getSharing() {
        return sharing;
    }

    public void setSharing(EquipmentSharing sharing) {
        this.sharing = sharing;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
