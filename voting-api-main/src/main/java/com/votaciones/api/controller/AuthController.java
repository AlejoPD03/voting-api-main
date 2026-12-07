package com.votaciones.api.controller;

import com.votaciones.api.dto.AuthResponse;
import com.votaciones.api.dto.LoginRequest;
import com.votaciones.api.dto.RegisterRequest;
import com.votaciones.api.service.AuthService;
import com.votaciones.api.service.RegistrationRateLimitService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/auth")
@Tag(name = "Autenticacion", description = "Registro de votantes e inicio de sesion con JWT")
public class AuthController {

    private final AuthService authService;
    private final RegistrationRateLimitService rateLimitService;

    public AuthController(AuthService authService, RegistrationRateLimitService rateLimitService) {
        this.authService = authService;
        this.rateLimitService = rateLimitService;
    }

    @PostMapping("/register")
    @Operation(summary = "Registrar un nuevo votante (con cedula, foto y proteccion anti-bots)")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest) {
        String clientIp = extractClientIp(httpRequest);

        // Defensa 2 anti-bots: Rate Limiting por IP (HTTP 429)
        long retryAfter = rateLimitService.checkAndRecordAttempt(clientIp);
        if (retryAfter > 0) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .header("Retry-After", String.valueOf(retryAfter))
                    .body(Map.of(
                            "error",
                            "Demasiados intentos de registro desde tu IP. Intenta de nuevo en " + retryAfter
                                    + " segundos."));
        }

        AuthResponse response = authService.registerVoter(request, clientIp);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    @Operation(summary = "Iniciar sesion (ADMIN o VOTER) y obtener token JWT")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        try {
            return ResponseEntity.ok(authService.login(request));
        } catch (BadCredentialsException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Email o contrasena incorrectos"));
        }
    }

    @GetMapping("/me")
    @Operation(summary = "Consultar el estado actualizado de aprobacion del usuario autenticado")
    public ResponseEntity<?> me(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Sesion no autenticada"));
        }
        return ResponseEntity.ok(authService.getCurrentUserStatus(authentication.getName()));
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}