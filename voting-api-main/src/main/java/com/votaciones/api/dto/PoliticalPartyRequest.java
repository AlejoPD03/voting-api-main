package com.votaciones.api.dto;

import jakarta.validation.constraints.NotBlank;

public class PoliticalPartyRequest {

    @NotBlank(message = "El nombre del partido es obligatorio")
    private String name;

    @NotBlank(message = "Las siglas son obligatorias")
    private String acronym;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAcronym() {
        return acronym;
    }

    public void setAcronym(String acronym) {
        this.acronym = acronym;
    }
}