package com.votaciones.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class RegisterRequest {

    @NotBlank(message = "El nombre es obligatorio")
    private String name;

    @NotBlank(message = "El email es obligatorio")
    @Email(message = "El email debe tener un formato valido")
    private String email;

    @NotBlank(message = "La contrasena es obligatoria")
    @Size(min = 6, message = "La contrasena debe tener al menos 6 caracteres")
    private String password;

    @NotBlank(message = "El numero de cedula es obligatorio")
    @Pattern(regexp = "^[0-9]{6,15}$", message = "La cedula debe contener entre 6 y 15 digitos numericos")
    private String documentNumber;

    @NotBlank(message = "La foto de la cedula es obligatoria")
    private String idPhotoData;

    // Token de verificacion Cloudflare Turnstile
    private String captchaToken;

    // Defensa 1 anti-bots (Honeypot): campo invisible que un humano nunca llena
    private String website;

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

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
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

    public String getCaptchaToken() {
        return captchaToken;
    }

    public void setCaptchaToken(String captchaToken) {
        this.captchaToken = captchaToken;
    }

    public String getWebsite() {
        return website;
    }

    public void setWebsite(String website) {
        this.website = website;
    }
}