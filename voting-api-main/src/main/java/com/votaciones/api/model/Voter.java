package com.votaciones.api.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDateTime;

@Entity
@Table(name = "voters")
public class Voter {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @NotBlank(message = "El nombre es obligatorio")
    @Column(nullable = false)
    private String name;

    @NotBlank(message = "El email es obligatorio")
    @Email(message = "El email debe tener un formato valido")
    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "has_voted", nullable = false)
    private boolean hasVoted = false;

    // Numero de cedula unico (nullable en BD por compatibilidad con votantes
    // previos)
    @Column(name = "document_number", unique = true)
    private String documentNumber;

    // Foto de la cedula en Data URL Base64; se oculta del listado GET /voters para
    // no hacerlo pesado
    @JsonIgnore
    @Column(name = "id_photo_data", columnDefinition = "TEXT")
    private String idPhotoData;

    // PENDING, APPROVED o REJECTED
    @Column(name = "approval_status")
    private String approvalStatus;

    @Column(name = "rejection_reason")
    private String rejectionReason;

    @Column(name = "reviewed_by")
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    public Voter() {
    }

    public Voter(String name, String email) {
        this.name = name;
        this.email = email;
        this.hasVoted = false;
        this.approvalStatus = STATUS_APPROVED;
    }

    public Voter(String name, String email, String documentNumber, String idPhotoData, String approvalStatus) {
        this.name = name;
        this.email = email;
        this.documentNumber = documentNumber;
        this.idPhotoData = idPhotoData;
        this.approvalStatus = approvalStatus;
        this.hasVoted = false;
    }

    @JsonProperty("hasIdPhoto")
    public boolean isHasIdPhoto() {
        return idPhotoData != null && !idPhotoData.isBlank();
    }

    @JsonIgnore
    public boolean isApproved() {
        return STATUS_APPROVED.equals(getApprovalStatus());
    }

    @JsonIgnore
    public boolean isPending() {
        return STATUS_PENDING.equals(getApprovalStatus());
    }

    @JsonIgnore
    public boolean isRejected() {
        return STATUS_REJECTED.equals(getApprovalStatus());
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

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public boolean isHasVoted() {
        return hasVoted;
    }

    public void setHasVoted(boolean hasVoted) {
        this.hasVoted = hasVoted;
    }

    public String getDocumentNumber() {
        return documentNumber;
    }

    public void setDocumentNumber(String documentNumber) {
        this.documentNumber = documentNumber;
    }

    public String getIdPhotoData() {
        return idPhotoData;
    }

    public void setIdPhotoData(String idPhotoData) {
        this.idPhotoData = idPhotoData;
    }

    // Si es un votante anterior a la Fase 3 (null en BD), se trata como APPROVED
    public String getApprovalStatus() {
        if (approvalStatus == null || approvalStatus.isBlank()) {
            return STATUS_APPROVED;
        }
        return approvalStatus;
    }

    public void setApprovalStatus(String approvalStatus) {
        this.approvalStatus = approvalStatus;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }

    public String getReviewedBy() {
        return reviewedBy;
    }

    public void setReviewedBy(String reviewedBy) {
        this.reviewedBy = reviewedBy;
    }

    public LocalDateTime getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(LocalDateTime reviewedAt) {
        this.reviewedAt = reviewedAt;
    }
}