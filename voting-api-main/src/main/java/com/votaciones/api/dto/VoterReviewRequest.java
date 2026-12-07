package com.votaciones.api.dto;

import jakarta.validation.constraints.NotNull;

public class VoterReviewRequest {

    @NotNull(message = "Debes indicar si el votante es aprobado o rechazado")
    private Boolean approved;

    // Obligatorio cuando approved es false
    private String reason;

    public Boolean getApproved() {
        return approved;
    }

    public void setApproved(Boolean approved) {
        this.approved = approved;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}