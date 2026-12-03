package com.calmaspace.gestionsalles.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Payment recording is reserved for AGENT_PAIEMENT and GERANT (GDS-51 CA1/CA2/CA4).
 */
@RestController
@RequestMapping("/api/paiements")
public class PaiementController {

    @PostMapping
    @PreAuthorize("hasAnyRole('AGENT_PAIEMENT', 'GERANT')")
    public ResponseEntity<Void> enregistrerPaiement(@RequestBody Map<String, Object> paiement) {
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
