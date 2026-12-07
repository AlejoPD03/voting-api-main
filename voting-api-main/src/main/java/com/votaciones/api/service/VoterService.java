package com.votaciones.api.service;

import com.votaciones.api.dto.VoterPhotoResponse;
import com.votaciones.api.dto.VoterRequest;
import com.votaciones.api.dto.VoterReviewRequest;
import com.votaciones.api.exception.BusinessRuleException;
import com.votaciones.api.exception.ResourceNotFoundException;
import com.votaciones.api.model.Voter;
import com.votaciones.api.repository.UserRepository;
import com.votaciones.api.repository.VoteRepository;
import com.votaciones.api.repository.VoterRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class VoterService {

    private final VoterRepository voterRepository;
    private final UserRepository userRepository;
    private final VoteRepository voteRepository;

    public VoterService(VoterRepository voterRepository,
            UserRepository userRepository,
            VoteRepository voteRepository) {
        this.voterRepository = voterRepository;
        this.userRepository = userRepository;
        this.voteRepository = voteRepository;
    }

    public Voter createVoter(VoterRequest request) {
        boolean emailExists = voterRepository.findAll().stream()
                .anyMatch(v -> v.getEmail() != null && v.getEmail().equalsIgnoreCase(request.getEmail()));
        if (emailExists) {
            throw new BusinessRuleException("Ya existe un votante registrado con ese correo");
        }

        Voter voter = new Voter(request.getName(), request.getEmail());
        voter.setApprovalStatus("APPROVED");
        return voterRepository.save(voter);
    }

    public List<Voter> getAllVoters(int page, int size) {
        return voterRepository.findAll(PageRequest.of(page, size)).getContent();
    }

    public Voter getVoterById(String id) {
        return voterRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Votante no encontrado con id: " + id));
    }

    public VoterPhotoResponse getVoterPhoto(String id) {
        Voter voter = getVoterById(id);
        return new VoterPhotoResponse(voter.getId(), voter.getDocumentNumber(), voter.getIdPhotoData());
    }

    @Transactional
    public Voter reviewVoter(String id, VoterReviewRequest request, String adminEmail) {
        Voter voter = getVoterById(id);
        boolean approved = Boolean.TRUE.equals(request.getApproved());

        if (!approved && (request.getReason() == null || request.getReason().isBlank())) {
            throw new BusinessRuleException("Debes indicar el motivo del rechazo");
        }

        voter.setApprovalStatus(approved ? "APPROVED" : "REJECTED");
        voter.setRejectionReason(approved ? null : request.getReason().trim());
        voter.setReviewedBy(adminEmail);
        voter.setReviewedAt(LocalDateTime.now());

        return voterRepository.save(voter);
    }

    @Transactional
    public Voter reviewVoter(String id, VoterReviewRequest request) {
        return reviewVoter(id, request, "admin@votaciones.com");
    }

    @Transactional
    public void deleteVoter(String id) {
        Voter voter = voterRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Votante no encontrado con id: " + id));

        // 1. Bloquea eliminar si el votante ya emitio su voto
        boolean hasCastVotes = voter.isHasVoted() || voteRepository.findAll().stream()
                .anyMatch(v -> id.equals(v.getVoterId()));
        if (hasCastVotes) {
            throw new BusinessRuleException(
                    "No se puede eliminar un votante que ya emitio su voto, para preservar la auditoria y evitar doble voto");
        }

        // 2. Elimina tambien la cuenta en 'users' para liberar el correo
        userRepository.findAll().stream()
                .filter(u -> u.getRole() == null || !String.valueOf(u.getRole()).toUpperCase().contains("ADMIN"))
                .filter(u -> id.equals(u.getVoterId())
                        || (voter.getEmail() != null && voter.getEmail().equalsIgnoreCase(u.getEmail())))
                .findFirst()
                .ifPresent(userRepository::delete);

        // 3. Elimina el registro en 'voters'
        voterRepository.delete(voter);
    }
}