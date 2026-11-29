package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.dto.SalleRequest;
import com.calmaspace.gestionsalles.dto.SalleResponse;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.service.SalleService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Contrôleur REST de gestion des salles, réservé au rôle GERANT.
 */
@RestController
@RequestMapping("/api/salles")
public class SalleController {

    private final SalleService salleService;

    public SalleController(SalleService salleService) {
        this.salleService = salleService;
    }

    /**
     * Retourne la liste de toutes les salles avec leurs caractéristiques.
     */
    @GetMapping
    @PreAuthorize("hasRole('GERANT')")
    public ResponseEntity<List<SalleResponse>> listSalles() {
        List<SalleResponse> salles = salleService.listerToutes().stream()
                .map(SalleResponse::from)
                .toList();
        return ResponseEntity.ok(salles);
    }

    /**
     * Retourne les informations d'une salle par son identifiant.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('GERANT')")
    public ResponseEntity<SalleResponse> getSalle(@PathVariable Long id) {
        return ResponseEntity.ok(SalleResponse.from(salleService.trouverParId(id)));
    }

    /**
     * Met à jour une salle existante après validation des règles métier.
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('GERANT')")
    public ResponseEntity<SalleResponse> updateSalle(@PathVariable Long id,
                                                     @Valid @RequestBody SalleRequest request) {
        Salle salleModifiee = salleService.modifier(id, request);
        return ResponseEntity.ok(SalleResponse.from(salleModifiee));
    }

    @PostMapping
    @PreAuthorize("hasRole('GERANT')")
    public ResponseEntity<Void> createSalle() {
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
