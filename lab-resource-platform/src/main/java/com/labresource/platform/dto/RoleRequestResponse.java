
package com.labresource.platform.dto;

import java.time.LocalDateTime;

public class RoleRequestResponse {

    private Long id;
    private Long userId;
    private String fullName;
    private String email;
    private String requestedRole;
    private String status;
    private LocalDateTime createdAt;
    private Long institutionId;
    private String institutionName;
    private Long departmentId;
    private String departmentName;
    private String rejectionReason;
    private LocalDateTime reviewedAt;

    public RoleRequestResponse(
            Long id,
            Long userId,
            String fullName,
            String email,
            String requestedRole,
            String status,
            LocalDateTime createdAt) {
        this(id, userId, fullName, email, requestedRole, status, createdAt, null, null, null, null, null, null);
    }

    public RoleRequestResponse(
            Long id,
            Long userId,
            String fullName,
            String email,
            String requestedRole,
            String status,
            LocalDateTime createdAt,
            Long institutionId,
            String institutionName,
            Long departmentId,
            String departmentName,
            String rejectionReason,
            LocalDateTime reviewedAt) {

        this.id = id;
        this.userId = userId;
        this.fullName = fullName;
        this.email = email;
        this.requestedRole = requestedRole;
        this.status = status;
        this.createdAt = createdAt;
        this.institutionId = institutionId;
        this.institutionName = institutionName;
        this.departmentId = departmentId;
        this.departmentName = departmentName;
        this.rejectionReason = rejectionReason;
        this.reviewedAt = reviewedAt;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getRequestedRole() {
        return requestedRole;
    }

    public String getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public Long getInstitutionId() {
        return institutionId;
    }

    public String getInstitutionName() {
        return institutionName;
    }

    public Long getDepartmentId() {
        return departmentId;
    }

    public String getDepartmentName() {
        return departmentName;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public LocalDateTime getReviewedAt() {
        return reviewedAt;
    }
}
