package com.votaciones.api.repository;

import com.votaciones.api.model.Candidate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CandidateRepository extends JpaRepository<Candidate, String> {

    Optional<Candidate> findByNameIgnoreCase(String name);
}