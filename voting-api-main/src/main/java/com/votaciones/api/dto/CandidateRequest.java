package com.votaciones.api.dto;

import jakarta.validation.constraints.NotBlank;

public class CandidateRequest {

    @NotBlank(message = "El nombre es obligatorio")
    private String name;

    @NotBlank(message = "El partyId es obligatorio")
    private String partyId;

    @NotBlank(message = "El electionId es obligatorio")
    private String electionId;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPartyId() {
        return partyId;
    }

    public void setPartyId(String partyId) {
        this.partyId = partyId;
    }

    public String getElectionId() {
        return electionId;
    }

    public void setElectionId(String electionId) {
        this.electionId = electionId;
    }
}