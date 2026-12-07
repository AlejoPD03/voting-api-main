package com.votaciones.api.dto;

import jakarta.validation.constraints.NotNull;

public class ExtensionDecisionRequest {

    @NotNull(message = "Debes indicar si apruebas o rechazas la solicitud")
    private Boolean approved;

    public Boolean getApproved() {
        return approved;
    }

    public void setApproved(Boolean approved) {
        this.approved = approved;
    }
}