package com.votaciones.api.controller;

import com.votaciones.api.dto.ElectionRequest;
import com.votaciones.api.model.Election;
import com.votaciones.api.service.ElectionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/elections")
@Tag(name = "Elecciones", description = "Gestion de procesos electorales")
public class ElectionController {

    private final ElectionService electionService;

    public ElectionController(ElectionService electionService) {
        this.electionService = electionService;
    }

    @PostMapping
    @Operation(summary = "Crear una nueva eleccion")
    public ResponseEntity<Election> createElection(@Valid @RequestBody ElectionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(electionService.createElection(request));
    }

    @GetMapping
    @Operation(summary = "Obtener la lista de elecciones (con paginacion)")
    public ResponseEntity<List<Election>> getAllElections(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(electionService.getAllElections(page, size));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener detalles de una eleccion por ID")
    public ResponseEntity<Election> getElectionById(@PathVariable String id) {
        return ResponseEntity.ok(electionService.getElectionById(id));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar una eleccion")
    public ResponseEntity<Void> deleteElection(@PathVariable String id) {
        electionService.deleteElection(id);
        return ResponseEntity.noContent().build();
    }
}