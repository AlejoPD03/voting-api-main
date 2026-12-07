package com.votaciones.api.dto;

/**
 * DTO de respuesta para enviar la foto de la cedula y los datos de
 * identificacion
 * de un votante al panel de administracion (GET /voters/{id}/photo).
 */
public class VoterPhotoResponse {

    private String voterId;
    private String documentNumber;
    private String idPhotoData;

    public VoterPhotoResponse() {
    }

    public VoterPhotoResponse(String idPhotoData) {
        this.idPhotoData = idPhotoData;
    }

    public VoterPhotoResponse(String voterId, String idPhotoData) {
        this.voterId = voterId;
        this.idPhotoData = idPhotoData;
    }

    public VoterPhotoResponse(String voterId, String documentNumber, String idPhotoData) {
        this.voterId = voterId;
        this.documentNumber = documentNumber;
        this.idPhotoData = idPhotoData;
    }

    public String getVoterId() {
        return voterId;
    }

    public void setVoterId(String voterId) {
        this.voterId = voterId;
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
}