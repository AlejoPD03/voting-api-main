package com.votaciones.api.controller;

import com.votaciones.api.dto.PoliticalPartyRequest;
import com.votaciones.api.model.PoliticalParty;
import com.votaciones.api.service.PoliticalPartyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/parties")
@Tag(name = "Partidos Politicos", description = "Gestion de partidos politicos")
public class PoliticalPartyController {

    private final PoliticalPartyService partyService;

    public PoliticalPartyController(PoliticalPartyService partyService) {
        this.partyService = partyService;
    }

    @PostMapping
    @Operation(summary = "Registrar un nuevo partido politico")
    public ResponseEntity<PoliticalParty> createParty(@Valid @RequestBody PoliticalPartyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(partyService.createParty(request));
    }

    @GetMapping
    @Operation(summary = "Obtener la lista de partidos politicos (con paginacion)")
    public ResponseEntity<List<PoliticalParty>> getAllParties(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(partyService.getAllParties(page, size));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener detalles de un partido por ID")
    public ResponseEntity<PoliticalParty> getPartyById(@PathVariable String id) {
        return ResponseEntity.ok(partyService.getPartyById(id));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar un partido politico")
    public ResponseEntity<Void> deleteParty(@PathVariable String id) {
        partyService.deleteParty(id);
        return ResponseEntity.noContent().build();
    }
}