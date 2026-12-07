package com.votaciones.api.service;

import com.votaciones.api.dto.CandidateStatistics;
import com.votaciones.api.dto.VoteRequest;
import com.votaciones.api.dto.VotingStatistics;
import com.votaciones.api.exception.BusinessRuleException;
import com.votaciones.api.exception.ResourceNotFoundException;
import com.votaciones.api.model.Candidate;
import com.votaciones.api.model.Election;
import com.votaciones.api.model.PoliticalParty;
import com.votaciones.api.model.User;
import com.votaciones.api.model.Vote;
import com.votaciones.api.model.Voter;
import com.votaciones.api.repository.CandidateRepository;
import com.votaciones.api.repository.ElectionRepository;
import com.votaciones.api.repository.PoliticalPartyRepository;
import com.votaciones.api.repository.UserRepository;
import com.votaciones.api.repository.VoteRepository;
import com.votaciones.api.repository.VoterRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class VoteService {

    private final VoteRepository voteRepository;
    private final VoterRepository voterRepository;
    private final CandidateRepository candidateRepository;
    private final ElectionRepository electionRepository;
    private final PoliticalPartyRepository partyRepository;
    private final UserRepository userRepository;

    public VoteService(VoteRepository voteRepository,
            VoterRepository voterRepository,
            CandidateRepository candidateRepository,
            ElectionRepository electionRepository,
            PoliticalPartyRepository partyRepository,
            UserRepository userRepository) {
        this.voteRepository = voteRepository;
        this.voterRepository = voterRepository;
        this.candidateRepository = candidateRepository;
        this.electionRepository = electionRepository;
        this.partyRepository = partyRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Vote castVote(VoteRequest request, String authenticatedEmail) {
        User user = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new BusinessRuleException("Usuario autenticado no encontrado"));

        String voterId = user.getVoterId();
        if (voterId == null || voterId.isBlank()) {
            throw new BusinessRuleException("Esta cuenta no tiene un perfil de votante asociado");
        }

        Voter voter = voterRepository.findById(voterId)
                .orElseThrow(() -> new ResourceNotFoundException("Votante no encontrado con id: " + voterId));

        // Bloquea el voto si el administrador aun no ha aprobado la cedula del votante
        if (voter.isPending()) {
            throw new BusinessRuleException(
                    "Tu cuenta esta pendiente de aprobacion por un administrador. Aun no puedes votar.");
        }
        if (voter.isRejected()) {
            String motivo = voter.getRejectionReason() != null && !voter.getRejectionReason().isBlank()
                    ? ": " + voter.getRejectionReason()
                    : "";
            throw new BusinessRuleException("Tu solicitud de registro fue rechazada" + motivo);
        }
        if (!voter.isApproved()) {
            throw new BusinessRuleException("Tu cuenta no esta habilitada para votar");
        }

        Election election = electionRepository.findByIdAndDeletedFalse(request.getElectionId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Eleccion no encontrada con id: " + request.getElectionId()));

        // Validacion en tiempo real de las 3 fases de la eleccion
        if (election.isInPreparation()) {
            throw new BusinessRuleException(
                    "La eleccion aun esta en fase de preparacion y todavia no se puede votar");
        }
        if (election.isClosed()) {
            throw new BusinessRuleException("La eleccion ya finalizo y no admite mas votos");
        }
        if (!election.isInVoting()) {
            throw new BusinessRuleException("La eleccion no se encuentra activa para votar");
        }

        if (voteRepository.existsByVoterIdAndElectionId(voter.getId(), election.getId())) {
            throw new BusinessRuleException("El votante ya ha emitido su voto en esta eleccion");
        }

        Candidate candidate = candidateRepository.findById(request.getCandidateId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Candidato no encontrado con id: " + request.getCandidateId()));

        if (!candidate.getElectionId().equals(election.getId())) {
            throw new BusinessRuleException("El candidato no pertenece a esta eleccion");
        }

        Vote vote = new Vote(voter.getId(), candidate.getId(), election.getId());
        Vote savedVote = voteRepository.save(vote);

        voter.setHasVoted(true);
        voterRepository.save(voter);

        candidate.setVotes(candidate.getVotes() + 1);
        candidateRepository.save(candidate);

        return savedVote;
    }

    public List<Vote> getAllVotes() {
        return voteRepository.findAll();
    }

    public VotingStatistics getStatistics() {
        List<Candidate> candidates = candidateRepository.findAll();
        long totalVotes = voteRepository.count();
        long totalVoters = voterRepository.count();
        long votersWhoVoted = voterRepository.findAll().stream()
                .filter(Voter::isHasVoted)
                .count();

        List<CandidateStatistics> results = candidates.stream()
                .map(c -> {
                    double percentage = totalVotes == 0 ? 0.0 : (c.getVotes() * 100.0) / totalVotes;
                    String partyName = partyRepository.findById(c.getPartyId())
                            .map(PoliticalParty::getName)
                            .orElse("Sin partido");
                    return new CandidateStatistics(
                            c.getId(),
                            c.getName(),
                            partyName,
                            c.getVotes(),
                            Math.round(percentage * 100.0) / 100.0);
                })
                .collect(Collectors.toList());

        return new VotingStatistics(totalVotes, totalVoters, votersWhoVoted, results);
    }
}