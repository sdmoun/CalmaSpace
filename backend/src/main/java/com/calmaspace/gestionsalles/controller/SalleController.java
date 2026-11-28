package com.calmaspace.gestionsalles.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Room management is reserved for the GERANT role (GDS-51 CA1/CA4).
 */
@RestController
@RequestMapping("/api/salles")
public class SalleController {

    @GetMapping
    @PreAuthorize("hasRole('GERANT')")
    public ResponseEntity<List<String>> listSalles() {
        return ResponseEntity.ok(List.of("Salle A", "Salle B", "Salle C"));
    }

    @PostMapping
    @PreAuthorize("hasRole('GERANT')")
    public ResponseEntity<Void> createSalle() {
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
