package com.votaciones.api.dto;

import jakarta.validation.constraints.NotBlank;

public class VoteRequest {

    @NotBlank(message = "El candidateId es obligatorio")
    private String candidateId;

    @NotBlank(message = "El electionId es obligatorio")
    private String electionId;

    public String getCandidateId() {
        return candidateId;
    }

    public void setCandidateId(String candidateId) {
        this.candidateId = candidateId;
    }

    public String getElectionId() {
        return electionId;
    }

    public void setElectionId(String electionId) {
        this.electionId = electionId;
    }
}