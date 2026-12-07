package com.votaciones.api.repository;

import com.votaciones.api.model.Election;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ElectionRepository extends JpaRepository<Election, String> {

    // Lista solo elecciones que no han sido eliminadas logicamente
    Page<Election> findByDeletedFalse(Pageable pageable);

    // Busca una eleccion especifica asegurando que no este eliminada logicamente
    Optional<Election> findByIdAndDeletedFalse(String id);
}