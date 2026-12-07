package com.votaciones.api.service;

import com.votaciones.api.dto.ExtensionCreateRequest;
import com.votaciones.api.exception.BusinessRuleException;
import com.votaciones.api.exception.ResourceNotFoundException;
import com.votaciones.api.model.Election;
import com.votaciones.api.model.ExtensionRequest;
import com.votaciones.api.repository.ElectionRepository;
import com.votaciones.api.repository.ExtensionRequestRepository;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Service
public class ElectionExtensionService {

    private final ElectionRepository electionRepository;
    private final ExtensionRequestRepository extensionRequestRepository;
    private final AdminRealtimeService realtimeService;
    private final TransactionTemplate transactionTemplate;
    private final long timeoutSeconds;

    // Candado para evitar condiciones de carrera entre el clic de aprobacion y el
    // vencimiento de los 5s
    private final Object decisionLock = new Object();
    private final ScheduledExecutorService expirationScheduler = Executors.newScheduledThreadPool(2);

    public ElectionExtensionService(
            ElectionRepository electionRepository,
            ExtensionRequestRepository extensionRequestRepository,
            AdminRealtimeService realtimeService,
            TransactionTemplate transactionTemplate,
            @Value("${voting.extension.timeout-seconds:5}") long timeoutSeconds) {
        this.electionRepository = electionRepository;
        this.extensionRequestRepository = extensionRequestRepository;
        this.realtimeService = realtimeService;
        this.transactionTemplate = transactionTemplate;
        this.timeoutSeconds = Math.max(1, timeoutSeconds);
    }

    public Map<String, Object> createExtensionRequest(ExtensionCreateRequest dto, String requesterEmail) {
        Map<String, Object> payload;
        String requestId;

        synchronized (decisionLock) {
            Election election = electionRepository.findByIdAndDeletedFalse(dto.getElectionId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Eleccion no encontrada con id: " + dto.getElectionId()));

            // Regla 1: Solo se puede extender durante la fase de VOTACION
            if (!election.isInVoting()) {
                throw new BusinessRuleException(
                        "Solo se puede solicitar una prorroga cuando la eleccion esta en fase de votacion");
            }

            LocalDateTime now = LocalDateTime.now();

            // Regla 2: Solo se permite AUMENTAR el plazo, nunca reducirlo
            if (!dto.getNewEndDate().isAfter(election.getEndDate()) || !dto.getNewEndDate().isAfter(now)) {
                throw new BusinessRuleException(
                        "La nueva fecha de cierre debe ser posterior a la fecha de cierre actual");
            }

            // Regla 3: Debe haber otro administrador conectado al mismo tiempo
            if (!realtimeService.hasOtherAdminOnline(requesterEmail)) {
                throw new BusinessRuleException(
                        "Para solicitar una prorroga debe haber otro administrador conectado al mismo tiempo");
            }

            // Limpia solicitudes pendientes vencidas de esta eleccion y valida que no haya
            // una activa
            List<ExtensionRequest> pendingList = extensionRequestRepository
                    .findByElectionIdAndStatus(election.getId(), ExtensionRequest.STATUS_PENDING);

            for (ExtensionRequest pending : pendingList) {
                if (!now.isBefore(pending.getExpiresAt())) {
                    pending.setStatus(ExtensionRequest.STATUS_EXPIRED);
                    pending.setRespondedAt(now);
                    extensionRequestRepository.save(pending);
                } else {
                    throw new BusinessRuleException(
                            "Ya existe una solicitud de prorroga pendiente para esta eleccion. Espera a que termine.");
                }
            }

            LocalDateTime expiresAt = now.plusSeconds(timeoutSeconds);
            ExtensionRequest saved = extensionRequestRepository.save(new ExtensionRequest(
                    election.getId(),
                    election.getTitle(),
                    requesterEmail,
                    election.getEndDate(),
                    dto.getNewEndDate(),
                    dto.getReason().trim(),
                    now,
                    expiresAt));

            requestId = saved.getId();
            payload = toPayload(saved);
        }

        // Programa la cancelacion automatica exacta al cumplirse los N segundos (por
        // defecto 5s)
        expirationScheduler.schedule(
                () -> expireIfPending(requestId),
                timeoutSeconds * 1000L,
                TimeUnit.MILLISECONDS);

        // Envia la alerta al instante al otro administrador conectado
        realtimeService.sendToOtherAdmins(requesterEmail, "extension-request", payload);

        return payload;
    }

    public Map<String, Object> respondToRequest(String requestId, boolean approved, String responderEmail) {
        Map<String, Object> resolvedPayload;
        boolean expiredNow = false;

        synchronized (decisionLock) {
            ExtensionRequest req = extensionRequestRepository.findById(requestId)
                    .orElseThrow(() -> new ResourceNotFoundException("Solicitud de prorroga no encontrada"));

            // Regla 4: El mismo administrador que la pidio NO puede aprobarla ni rechazarla
            if (req.getRequestedByEmail().equalsIgnoreCase(responderEmail)) {
                throw new BusinessRuleException(
                        "No puedes responder tu propia solicitud. Debe aprobarla otro administrador.");
            }

            if (!ExtensionRequest.STATUS_PENDING.equals(req.getStatus())) {
                throw new BusinessRuleException(
                        "Esta solicitud ya fue resuelta con estado: " + req.getStatus());
            }

            LocalDateTime now = LocalDateTime.now();

            // Regla 5: Si se vencio el plazo de 5 segundos, se cancela automaticamente
            if (!now.isBefore(req.getExpiresAt())) {
                req.setStatus(ExtensionRequest.STATUS_EXPIRED);
                req.setRespondedAt(now);
                extensionRequestRepository.save(req);
                resolvedPayload = toPayload(req);
                expiredNow = true;
            } else if (approved) {
                resolvedPayload = transactionTemplate.execute(status -> {
                    Election election = electionRepository.findByIdAndDeletedFalse(req.getElectionId())
                            .orElseThrow(() -> new ResourceNotFoundException("Eleccion no encontrada"));

                    if (!election.isInVoting()) {
                        req.setStatus(ExtensionRequest.STATUS_EXPIRED);
                        req.setRespondedAt(now);
                        extensionRequestRepository.save(req);
                        throw new BusinessRuleException(
                                "La eleccion ya salio de la fase de votacion y no puede extenderse");
                    }

                    election.setEndDate(req.getNewEndDate());
                    electionRepository.save(election);

                    req.setStatus(ExtensionRequest.STATUS_APPROVED);
                    req.setRespondedByEmail(responderEmail);
                    req.setRespondedAt(now);
                    extensionRequestRepository.save(req);

                    return toPayload(req);
                });
            } else {
                req.setStatus(ExtensionRequest.STATUS_REJECTED);
                req.setRespondedByEmail(responderEmail);
                req.setRespondedAt(now);
                extensionRequestRepository.save(req);
                resolvedPayload = toPayload(req);
            }
        }

        // Notifica el desenlace en vivo a ambos administradores
        realtimeService.broadcastToAllAdmins("extension-resolved", resolvedPayload);

        if (expiredNow) {
            throw new BusinessRuleException(
                    "El plazo de " + timeoutSeconds + " segundos vencio. La solicitud fue cancelada automaticamente.");
        }

        return resolvedPayload;
    }

    public List<?> getRecentRequests() {
        LocalDateTime now = LocalDateTime.now();
        List<ExtensionRequest> list = extensionRequestRepository.findTop20ByOrderByCreatedAtDesc();
        for (ExtensionRequest req : list) {
            if (ExtensionRequest.STATUS_PENDING.equals(req.getStatus()) && !now.isBefore(req.getExpiresAt())) {
                req.setStatus(ExtensionRequest.STATUS_EXPIRED);
                req.setRespondedAt(now);
                extensionRequestRepository.save(req);
            }
        }
        return list.stream().map(this::toPayload).toList();
    }

    private void expireIfPending(String requestId) {
        Map<String, Object> expiredPayload = null;

        synchronized (decisionLock) {
            ExtensionRequest req = extensionRequestRepository.findById(requestId).orElse(null);
            if (req != null && ExtensionRequest.STATUS_PENDING.equals(req.getStatus())) {
                req.setStatus(ExtensionRequest.STATUS_EXPIRED);
                req.setRespondedAt(LocalDateTime.now());
                extensionRequestRepository.save(req);
                expiredPayload = toPayload(req);
            }
        }

        if (expiredPayload != null) {
            realtimeService.broadcastToAllAdmins("extension-resolved", expiredPayload);
        }
    }

    private Map<String, Object> toPayload(ExtensionRequest req) {
        long remainingMs = 0L;
        if (ExtensionRequest.STATUS_PENDING.equals(req.getStatus()) && req.getExpiresAt() != null) {
            remainingMs = Math.max(0L, Duration.between(LocalDateTime.now(), req.getExpiresAt()).toMillis());
        }

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", req.getId());
        map.put("electionId", req.getElectionId());
        map.put("electionTitle", req.getElectionTitle());
        map.put("requestedByEmail", req.getRequestedByEmail());
        map.put("respondedByEmail", req.getRespondedByEmail());
        map.put("currentEndDate", req.getCurrentEndDate() != null ? req.getCurrentEndDate().toString() : null);
        map.put("newEndDate", req.getNewEndDate() != null ? req.getNewEndDate().toString() : null);
        map.put("reason", req.getReason());
        map.put("status", req.getStatus());
        map.put("createdAt", req.getCreatedAt() != null ? req.getCreatedAt().toString() : null);
        map.put("expiresAt", req.getExpiresAt() != null ? req.getExpiresAt().toString() : null);
        map.put("respondedAt", req.getRespondedAt() != null ? req.getRespondedAt().toString() : null);
        map.put("timeoutSeconds", timeoutSeconds);
        map.put("remainingMs", remainingMs);
        return map;
    }

    @PreDestroy
    public void shutdown() {
        expirationScheduler.shutdownNow();
    }
}