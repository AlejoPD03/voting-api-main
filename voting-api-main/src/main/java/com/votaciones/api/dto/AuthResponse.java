package com.votaciones.api.dto;

public class AuthResponse {

    private String token;
    private String email;
    private String role;
    private String voterId;
    private String approvalStatus;
    private String rejectionReason;

    public AuthResponse(String token, String email, String role, String voterId) {
        this(token, email, role, voterId, null, null);
    }

    public AuthResponse(String token, String email, String role, String voterId,
            String approvalStatus, String rejectionReason) {
        this.token = token;
        this.email = email;
        this.role = role;
        this.voterId = voterId;
        this.approvalStatus = approvalStatus;
        this.rejectionReason = rejectionReason;
    }

    public String getToken() {
        return token;
    }

    public String getEmail() {
        return email;
    }

    public String getRole() {
        return role;
    }

    public String getVoterId() {
        return voterId;
    }

    public String getApprovalStatus() {
        return approvalStatus;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }
}