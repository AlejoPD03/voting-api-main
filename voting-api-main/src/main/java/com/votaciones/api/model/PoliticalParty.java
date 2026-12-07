package com.votaciones.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;

@Entity
@Table(name = "political_parties")
public class PoliticalParty {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @NotBlank(message = "El nombre del partido es obligatorio")
    @Column(nullable = false)
    private String name;

    @NotBlank(message = "Las siglas son obligatorias")
    @Column(nullable = false, unique = true)
    private String acronym;

    public PoliticalParty() {
    }

    public PoliticalParty(String name, String acronym) {
        this.name = name;
        this.acronym = acronym;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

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