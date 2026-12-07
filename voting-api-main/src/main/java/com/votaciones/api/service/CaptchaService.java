package com.votaciones.api.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.votaciones.api.exception.BusinessRuleException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Service
public class CaptchaService {

    private static final String VERIFY_URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify";

    private final String secretKey;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public CaptchaService(
            // Por defecto usa la clave de pruebas oficial de Cloudflare para localhost.
            // En produccion, configura TURNSTILE_SECRET_KEY en tu archivo .env
            @Value("${app.turnstile.secret-key:1x0000000000000000000000000000000AA}") String secretKey,
            ObjectMapper objectMapper) {
        this.secretKey = secretKey;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public void verifyToken(String token, String clientIp) {
        if (token == null || token.isBlank()) {
            throw new BusinessRuleException("Debes completar la verificacion CAPTCHA antes de registrarte");
        }

        try {
            StringBuilder formBody = new StringBuilder();
            formBody.append("secret=").append(URLEncoder.encode(secretKey, StandardCharsets.UTF_8));
            formBody.append("&response=").append(URLEncoder.encode(token.trim(), StandardCharsets.UTF_8));
            if (clientIp != null && !clientIp.isBlank()) {
                formBody.append("&remoteip=").append(URLEncoder.encode(clientIp.trim(), StandardCharsets.UTF_8));
            }

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(VERIFY_URL))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(formBody.toString()))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                throw new BusinessRuleException("No se pudo validar el CAPTCHA. Intenta de nuevo.");
            }

            JsonNode json = objectMapper.readTree(response.body());
            boolean success = json.path("success").asBoolean(false);
            if (!success) {
                throw new BusinessRuleException(
                        "Verificacion CAPTCHA invalida o expirada. Completa el reto nuevamente.");
            }
        } catch (BusinessRuleException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessRuleException("Error al verificar el CAPTCHA. Revisa tu conexion e intenta de nuevo.");
        }
    }
}