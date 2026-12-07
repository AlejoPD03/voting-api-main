package com.votaciones.api.repository;

import com.votaciones.api.model.Vote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface VoteRepository extends JpaRepository<Vote, String> {

    Optional<Vote> findByVoterId(String voterId);

    boolean existsByVoterIdAndElectionId(String voterId, String electionId);

    long countByCandidateId(String candidateId);
}