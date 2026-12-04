
package com.labresource.platform.dto;

import jakarta.validation.constraints.NotNull;

public class WorkOrderAssignDTO {

    @NotNull(message = "Technician ID is required")
    private Long technicianId;

    public Long getTechnicianId() {
        return technicianId;
    }

    public void setTechnicianId(Long technicianId) {
        this.technicianId = technicianId;
    }
}
