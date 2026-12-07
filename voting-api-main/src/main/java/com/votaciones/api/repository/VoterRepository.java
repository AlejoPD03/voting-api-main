package com.votaciones.api.repository;

import com.votaciones.api.model.Voter;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface VoterRepository extends JpaRepository<Voter, String> {

    Optional<Voter> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByDocumentNumber(String documentNumber);

    Optional<Voter> findByDocumentNumber(String documentNumber);
}