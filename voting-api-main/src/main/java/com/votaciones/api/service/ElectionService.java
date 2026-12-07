package com.votaciones.api.service;

import com.votaciones.api.dto.ElectionRequest;
import com.votaciones.api.exception.BusinessRuleException;
import com.votaciones.api.exception.ResourceNotFoundException;
import com.votaciones.api.model.Election;
import com.votaciones.api.repository.ElectionRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class ElectionService {

    private final ElectionRepository electionRepository;
    private final AdminRealtimeService realtimeService;

    public ElectionService(ElectionRepository electionRepository, AdminRealtimeService realtimeService) {
        this.electionRepository = electionRepository;
        this.realtimeService = realtimeService;
    }

    public Election createElection(ElectionRequest request) {
        LocalDateTime now = LocalDateTime.now();

        if (!request.getStartDate().isAfter(now)) {
            throw new BusinessRuleException(
                    "La fecha de inicio de votacion debe ser posterior a la hora actual para permitir la fase de preparacion");
        }

        if (!request.getEndDate().isAfter(request.getStartDate())) {
            throw new BusinessRuleException(
                    "La fecha de fin debe ser posterior a la fecha de inicio de votacion");
        }

        Election election = new Election(
                request.getTitle(),
                request.getStartDate(),
                request.getEndDate());

        Election saved = electionRepository.save(election);
        realtimeService.broadcastToAllAdmins("data-updated", Map.of("entity", "elections"));
        return saved;
    }

    public List<Election> getAllElections(int page, int size) {
        return electionRepository.findByDeletedFalse(PageRequest.of(page, size)).getContent();
    }

    public Election getElectionById(String id) {
        return electionRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("Eleccion no encontrada con id: " + id));
    }

    public void deleteElection(String id) {
        Election election = electionRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("Eleccion no encontrada con id: " + id));

        if (!election.isClosed()) {
            throw new BusinessRuleException(
                    "Solo se puede eliminar una eleccion cuando ya haya finalizado (estado CERRADA)");
        }

        election.setDeleted(true);
        electionRepository.save(election);
        realtimeService.broadcastToAllAdmins("data-updated", Map.of("entity", "elections"));
    }
}