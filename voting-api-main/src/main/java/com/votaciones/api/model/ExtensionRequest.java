package com.votaciones.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "extension_requests")
public class ExtensionRequest {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_EXPIRED = "EXPIRED";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(name = "election_id", nullable = false)
    private String electionId;

    @Column(name = "election_title", nullable = false)
    private String electionTitle;

    @Column(name = "requested_by_email", nullable = false)
    private String requestedByEmail;

    @Column(name = "responded_by_email")
    private String respondedByEmail;

    @Column(name = "current_end_date", nullable = false)
    private LocalDateTime currentEndDate;

    @Column(name = "new_end_date", nullable = false)
    private LocalDateTime newEndDate;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(nullable = false)
    private String status = STATUS_PENDING;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    public ExtensionRequest() {
    }

    public ExtensionRequest(
            String electionId,
            String electionTitle,
            String requestedByEmail,
            LocalDateTime currentEndDate,
            LocalDateTime newEndDate,
            String reason,
            LocalDateTime createdAt,
            LocalDateTime expiresAt) {
        this.electionId = electionId;
        this.electionTitle = electionTitle;
        this.requestedByEmail = requestedByEmail;
        this.currentEndDate = currentEndDate;
        this.newEndDate = newEndDate;
        this.reason = reason;
        this.status = STATUS_PENDING;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getElectionId() {
        return electionId;
    }

    public void setElectionId(String electionId) {
        this.electionId = electionId;
    }

    public String getElectionTitle() {
        return electionTitle;
    }

    public void setElectionTitle(String electionTitle) {
        this.electionTitle = electionTitle;
    }

    public String getRequestedByEmail() {
        return requestedByEmail;
    }

    public void setRequestedByEmail(String requestedByEmail) {
        this.requestedByEmail = requestedByEmail;
    }

    public String getRespondedByEmail() {
        return respondedByEmail;
    }

    public void setRespondedByEmail(String respondedByEmail) {
        this.respondedByEmail = respondedByEmail;
    }

    public LocalDateTime getCurrentEndDate() {
        return currentEndDate;
    }

    public void setCurrentEndDate(LocalDateTime currentEndDate) {
        this.currentEndDate = currentEndDate;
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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public LocalDateTime getRespondedAt() {
        return respondedAt;
    }

    public void setRespondedAt(LocalDateTime respondedAt) {
        this.respondedAt = respondedAt;
    }
}