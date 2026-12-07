package com.votaciones.api.controller;

import com.votaciones.api.dto.ExtensionCreateRequest;
import com.votaciones.api.dto.ExtensionDecisionRequest;
import com.votaciones.api.service.AdminRealtimeService;
import com.votaciones.api.service.ElectionExtensionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

@RestController
@RequestMapping("/admin")
@Tag(name = "Administracion en Tiempo Real", description = "Presencia de administradores y prorrogas de emergencia")
public class AdminExtensionController {

    private final AdminRealtimeService realtimeService;
    private final ElectionExtensionService extensionService;

    public AdminExtensionController(
            AdminRealtimeService realtimeService,
            ElectionExtensionService extensionService) {
        this.realtimeService = realtimeService;
        this.extensionService = extensionService;
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Canal SSE en tiempo real para presencia y alertas entre administradores")
    public SseEmitter stream(Authentication authentication) {
        return realtimeService.connect(authentication.getName());
    }

    @PostMapping("/stream/disconnect")
    @Operation(summary = "Notifica desconexion inmediata del administrador al salir")
    public ResponseEntity<Void> disconnect(Authentication authentication) {
        realtimeService.disconnectAllForAdmin(authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/extensions")
    @Operation(summary = "Historial reciente de solicitudes de prorroga")
    public ResponseEntity<?> listExtensions() {
        return ResponseEntity.ok(extensionService.getRecentRequests());
    }

    @PostMapping("/extensions")
    @Operation(summary = "Solicitar prorroga de emergencia (requiere otro admin conectado)")
    public ResponseEntity<?> createExtension(
            @Valid @RequestBody ExtensionCreateRequest request,
            Authentication authentication) {
        Map<String, Object> created = extensionService.createExtensionRequest(request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/extensions/{id}/respond")
    @Operation(summary = "Aprobar o rechazar una solicitud de prorroga dentro del plazo de 5 segundos")
    public ResponseEntity<?> respondExtension(
            @PathVariable String id,
            @Valid @RequestBody ExtensionDecisionRequest decision,
            Authentication authentication) {
        Map<String, Object> result = extensionService.respondToRequest(
                id,
                Boolean.TRUE.equals(decision.getApproved()),
                authentication.getName());
        return ResponseEntity.ok(result);
    }
}