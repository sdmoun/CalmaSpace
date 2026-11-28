package com.calmaspace.gestionsalles.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Pricing is reserved for the GERANT role (GDS-51 CA1/CA4).
 */
@RestController
@RequestMapping("/api/tarifs")
public class TarifController {

    @GetMapping
    @PreAuthorize("hasRole('GERANT')")
    public ResponseEntity<Map<String, Double>> listTarifs() {
        return ResponseEntity.ok(Map.of("Salle A", 50.0, "Salle B", 75.0, "Salle C", 100.0));
    }
}
