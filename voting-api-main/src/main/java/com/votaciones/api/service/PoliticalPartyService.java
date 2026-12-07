package com.votaciones.api.service;

import com.votaciones.api.dto.PoliticalPartyRequest;
import com.votaciones.api.exception.BusinessRuleException;
import com.votaciones.api.exception.ResourceNotFoundException;
import com.votaciones.api.model.Candidate;
import com.votaciones.api.model.PoliticalParty;
import com.votaciones.api.repository.CandidateRepository;
import com.votaciones.api.repository.ElectionRepository;
import com.votaciones.api.repository.PoliticalPartyRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PoliticalPartyService {

    private final PoliticalPartyRepository partyRepository;
    private final CandidateRepository candidateRepository;
    private final ElectionRepository electionRepository;

    public PoliticalPartyService(PoliticalPartyRepository partyRepository,
            CandidateRepository candidateRepository,
            ElectionRepository electionRepository) {
        this.partyRepository = partyRepository;
        this.candidateRepository = candidateRepository;
        this.electionRepository = electionRepository;
    }

    public PoliticalParty createParty(PoliticalPartyRequest request) {
        if (partyRepository.existsByAcronymIgnoreCase(request.getAcronym())) {
            throw new BusinessRuleException("Ya existe un partido politico con las siglas: " + request.getAcronym());
        }
        PoliticalParty party = new PoliticalParty(request.getName(), request.getAcronym());
        return partyRepository.save(party);
    }

    public List<PoliticalParty> getAllParties(int page, int size) {
        return partyRepository.findAll(PageRequest.of(page, size)).getContent();
    }

    public PoliticalParty getPartyById(String id) {
        return partyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Partido politico no encontrado con id: " + id));
    }

    public void deleteParty(String id) {
        if (!partyRepository.existsById(id)) {
            throw new ResourceNotFoundException("Partido politico no encontrado con id: " + id);
        }

        // Busca todos los candidatos vinculados a este partido
        List<Candidate> partyCandidates = candidateRepository.findAll().stream()
                .filter(c -> id.equals(c.getPartyId()))
                .toList();

        // Si algun candidato esta en una eleccion que ya inicio o cerro, bloquea el borrado del partido
        boolean usedInLockedElection = partyCandidates.stream()
                .anyMatch(c -> electionRepository.findById(c.getElectionId())
                        .map(e -> e.isDeleted() || !e.isInPreparation())
                        .orElse(false));

        if (usedInLockedElection) {
            throw new BusinessRuleException(
                    "No se puede eliminar un partido que tiene candidatos en elecciones que ya salieron de la fase de preparacion");
        }

        // Si tiene candidatos en preparacion, pide retirarlos primero para no dejar datos huerfanos
        if (!partyCandidates.isEmpty()) {
            throw new BusinessRuleException(
                    "Este partido tiene candidatos asignados en fase de preparacion; eliminalos primero antes de borrar el partido");
        }

        partyRepository.deleteById(id);
    }
}