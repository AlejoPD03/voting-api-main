package com.votaciones.api.repository;

import com.votaciones.api.model.PoliticalParty;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PoliticalPartyRepository extends JpaRepository<PoliticalParty, String> {

    boolean existsByAcronymIgnoreCase(String acronym);
}