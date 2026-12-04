package com.labresource.platform.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Entity
@Table(
        name = "usage_charges",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_usage_charge_booking",
                        columnNames = "booking_id"
                )
        },
        indexes = {
                @Index(name = "idx_charge_user", columnList = "user_id"),
                @Index(name = "idx_charge_institution", columnList = "institution_id"),
                @Index(name = "idx_charge_user_institution", columnList = "user_institution_id"),
                @Index(name = "idx_charge_department", columnList = "department_id"),
                @Index(name = "idx_charge_type", columnList = "charge_type"),
                @Index(name = "idx_charge_status", columnList = "charge_status"),
                @Index(name = "idx_charge_date", columnList = "charge_date"),
                @Index(name = "idx_charge_period", columnList = "charge_period"),
                @Index(name = "idx_charge_created", columnList = "created_at")
        }
)
public class UsageCharge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // One charge per completed booking
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false, unique = true)
    private Booking booking;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    // Owning institution of the equipment
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "institution_id")
    private Institution institution;

    // User's institution at charge creation time (billable customer for EXTERNAL charges)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_institution_id")
    private Institution userInstitution;

    // Optional usage log reference
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usage_log_id")
    private UsageLog usageLog;

    // Applicable sharing agreement for EXTERNAL charges
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sharing_agreement_id")
    private SharingAgreement sharingAgreement;

    // Department of the user at charge creation time
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    @Enumerated(EnumType.STRING)
    @Column(name = "charge_type", nullable = false, length = 20)
    private ChargeType chargeType;

    @Enumerated(EnumType.STRING)
    @Column(name = "charge_status", nullable = false, length = 20)
    private ChargeStatus chargeStatus = ChargeStatus.PENDING;

    // Actual usage snapshot
    @Column(name = "actual_usage_minutes", nullable = false)
    private Long actualUsageMinutes;

    // Rate snapshot at the time of charge creation
    @Column(name = "hourly_rate", nullable = false, precision = 12, scale = 2)
    private BigDecimal hourlyRate;

    @Column(name = "amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency = "INR";

    @Column(name = "charge_date")
    private LocalDate chargeDate;

    @Column(name = "charge_period", length = 7)
    private String chargePeriod;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now(ZoneOffset.UTC);

    public UsageCharge() {
    }

    public Long getId() {
        return id;
    }

    public Booking getBooking() {
        return booking;
    }

    public void setBooking(Booking booking) {
        this.booking = booking;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public Equipment getEquipment() {
        return equipment;
    }

    public void setEquipment(Equipment equipment) {
        this.equipment = equipment;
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

    public ChargeType getChargeType() {
        return chargeType;
    }

    public void setChargeType(ChargeType chargeType) {
        this.chargeType = chargeType;
    }

    public ChargeStatus getChargeStatus() {
        return chargeStatus;
    }

    public void setChargeStatus(ChargeStatus chargeStatus) {
        this.chargeStatus = chargeStatus;
    }

    public Long getActualUsageMinutes() {
        return actualUsageMinutes;
    }

    public void setActualUsageMinutes(Long actualUsageMinutes) {
        this.actualUsageMinutes = actualUsageMinutes;
    }

    public BigDecimal getHourlyRate() {
        return hourlyRate;
    }

    public void setHourlyRate(BigDecimal hourlyRate) {
        this.hourlyRate = hourlyRate;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public Institution getUserInstitution() {
        return userInstitution;
    }

    public void setUserInstitution(Institution userInstitution) {
        this.userInstitution = userInstitution;
    }

    public UsageLog getUsageLog() {
        return usageLog;
    }

    public void setUsageLog(UsageLog usageLog) {
        this.usageLog = usageLog;
    }

    public SharingAgreement getSharingAgreement() {
        return sharingAgreement;
    }

    public void setSharingAgreement(SharingAgreement sharingAgreement) {
        this.sharingAgreement = sharingAgreement;
    }

    public LocalDate getChargeDate() {
        return chargeDate;
    }

    public void setChargeDate(LocalDate chargeDate) {
        this.chargeDate = chargeDate;
    }

    public String getChargePeriod() {
        return chargePeriod;
    }

    public void setChargePeriod(String chargePeriod) {
        this.chargePeriod = chargePeriod;
    }
}