
package com.labresource.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ServiceLogCreateDTO {

    @NotBlank(message = "Service log notes are required")
    @Size(max = 2000, message = "Notes cannot exceed 2000 characters")
    private String notes;

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
