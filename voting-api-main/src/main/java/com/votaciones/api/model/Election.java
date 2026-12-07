package com.votaciones.api.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

@Entity
@Table(name = "elections")
public class Election {

    // Estados oficiales del ciclo de vida de una eleccion
    public static final String STATUS_PREPARATION = "PREPARATION";
    public static final String STATUS_VOTING = "VOTING";
    public static final String STATUS_CLOSED = "CLOSED";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @NotBlank(message = "El titulo es obligatorio")
    @Column(nullable = false)
    private String title;

    // Fecha y hora en que termina la preparacion e inicia la votacion
    @NotNull(message = "La fecha de inicio es obligatoria")
    @Column(name = "start_date", nullable = false)
    private LocalDateTime startDate;

    // Fecha y hora en que finaliza la votacion y la eleccion pasa a CERRADA
    @NotNull(message = "La fecha de fin es obligatoria")
    @Column(name = "end_date", nullable = false)
    private LocalDateTime endDate;

    @Column(nullable = false)
    private String status = STATUS_PREPARATION;

    // Borrado logico: si es true se oculta de la interfaz, pero la eleccion y sus
    // votos siguen en la BD
    @Column(name = "deleted", columnDefinition = "boolean default false")
    private Boolean deleted = false;

    public Election() {
    }

    public Election(String title, LocalDateTime startDate, LocalDateTime endDate) {
        this.title = title;
        this.startDate = startDate;
        this.endDate = endDate;
        this.deleted = false;
        this.status = calculatePhase();
    }

    // Se conserva este constructor por compatibilidad con el resto del proyecto
    public Election(String title, LocalDateTime startDate, LocalDateTime endDate, String status) {
        this.title = title;
        this.startDate = startDate;
        this.endDate = endDate;
        this.deleted = false;
        this.status = calculatePhase();
    }

    // Antes de guardar o actualizar en Supabase, sincroniza el campo status con la
    // fase actual
    @PrePersist
    @PreUpdate
    private void syncStatus() {
        if (this.deleted == null) {
            this.deleted = false;
        }
        this.status = calculatePhase();
    }

    /**
     * Calcula la fase real comparando la hora actual contra startDate y endDate.
     * Asi nunca dependemos de un texto viejo guardado en la base de datos.
     */
    private String calculatePhase() {
        if (this.startDate == null || this.endDate == null) {
            return (this.status == null || this.status.isBlank()) ? STATUS_PREPARATION : this.status;
        }

        LocalDateTime now = LocalDateTime.now();

        if (now.isBefore(this.startDate)) {
            return STATUS_PREPARATION;
        }
        if (now.isBefore(this.endDate)) {
            return STATUS_VOTING;
        }
        return STATUS_CLOSED;
    }

    @JsonIgnore
    public boolean isInPreparation() {
        return STATUS_PREPARATION.equals(calculatePhase());
    }

    @JsonIgnore
    public boolean isInVoting() {
        return STATUS_VOTING.equals(calculatePhase());
    }

    @JsonIgnore
    public boolean isClosed() {
        return STATUS_CLOSED.equals(calculatePhase());
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public LocalDateTime getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDateTime startDate) {
        this.startDate = startDate;
    }

    public LocalDateTime getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDateTime endDate) {
        this.endDate = endDate;
    }

    // Siempre devuelve el estado real calculado al instante (PREPARATION, VOTING o
    // CLOSED)
    public String getStatus() {
        return calculatePhase();
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isDeleted() {
        return Boolean.TRUE.equals(this.deleted);
    }

    public void setDeleted(boolean deleted) {
        this.deleted = deleted;
    }
}