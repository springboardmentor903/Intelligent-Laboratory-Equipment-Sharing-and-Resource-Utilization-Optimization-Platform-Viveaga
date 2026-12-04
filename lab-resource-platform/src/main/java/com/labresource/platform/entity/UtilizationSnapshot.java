package com.labresource.platform.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Entity
@Table(
        name = "utilization_snapshots",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_utilization_snapshot_scope_date",
                        columnNames = {"institution_id", "department_id", "snapshot_date"}
                )
        },
        indexes = {
                @Index(name = "idx_util_snapshot_inst_month", columnList = "institution_id, year_month"),
                @Index(name = "idx_util_snapshot_inst_date", columnList = "institution_id, snapshot_date")
        }
)
public class UtilizationSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "institution_id", nullable = false)
    private Institution institution;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    @Column(name = "snapshot_date", nullable = false)
    private LocalDate snapshotDate;

    @Column(name = "year_month", nullable = false, length = 7)
    private String yearMonth;

    @Column(name = "utilization_percentage", nullable = false, precision = 6, scale = 2)
    private BigDecimal utilizationPercentage;

    @Column(name = "target_percentage", precision = 6, scale = 2)
    private BigDecimal targetPercentage;

    @Column(name = "used_hours", nullable = false, precision = 12, scale = 2)
    private BigDecimal usedHours;

    @Column(name = "available_hours", nullable = false, precision = 12, scale = 2)
    private BigDecimal availableHours;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now(ZoneOffset.UTC);

    public UtilizationSnapshot() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Institution getInstitution() {
        return institution;
    }

    public void setInstitution(Institution institution) {
        this.institution = institution;
    }

    public Department getDepartment() {
        return department;
    }

    public void setDepartment(Department department) {
        this.department = department;
    }

    public LocalDate getSnapshotDate() {
        return snapshotDate;
    }

    public void setSnapshotDate(LocalDate snapshotDate) {
        this.snapshotDate = snapshotDate;
    }

    public String getYearMonth() {
        return yearMonth;
    }

    public void setYearMonth(String yearMonth) {
        this.yearMonth = yearMonth;
    }

    public BigDecimal getUtilizationPercentage() {
        return utilizationPercentage;
    }

    public void setUtilizationPercentage(BigDecimal utilizationPercentage) {
        this.utilizationPercentage = utilizationPercentage;
    }

    public BigDecimal getTargetPercentage() {
        return targetPercentage;
    }

    public void setTargetPercentage(BigDecimal targetPercentage) {
        this.targetPercentage = targetPercentage;
    }

    public BigDecimal getUsedHours() {
        return usedHours;
    }

    public void setUsedHours(BigDecimal usedHours) {
        this.usedHours = usedHours;
    }

    public BigDecimal getAvailableHours() {
        return availableHours;
    }

    public void setAvailableHours(BigDecimal availableHours) {
        this.availableHours = availableHours;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
