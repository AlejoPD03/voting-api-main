package com.votaciones.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public class ExtensionCreateRequest {

    @NotBlank(message = "El id de la eleccion es obligatorio")
    private String electionId;

    @NotNull(message = "La nueva fecha de fin es obligatoria")
    private LocalDateTime newEndDate;

    @NotBlank(message = "Debes indicar el motivo extremo de la prorroga")
    private String reason;

    public String getElectionId() {
        return electionId;
    }

    public void setElectionId(String electionId) {
        this.electionId = electionId;
    }

    public LocalDateTime getNewEndDate() {
        return newEndDate;
    }

    public void setNewEndDate(LocalDateTime newEndDate) {
        this.newEndDate = newEndDate;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}