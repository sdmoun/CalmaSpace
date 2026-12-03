package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.dto.EnregistrerPaiementRequest;
import com.calmaspace.gestionsalles.dto.PaiementAEffectuerResponse;
import com.calmaspace.gestionsalles.dto.RecuPaiementResponse;
import com.calmaspace.gestionsalles.service.PaiementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Payment recording is reserved for AGENT_PAIEMENT and GERANT (GDS-51 CA1/CA2/CA4).
 */
@RestController
@RequestMapping("/api/paiements")
@RequiredArgsConstructor
public class PaiementController {

    private final PaiementService paiementService;

    @PostMapping
    @PreAuthorize("hasAnyRole('AGENT_PAIEMENT', 'GERANT')")
    public ResponseEntity<RecuPaiementResponse> enregistrerPaiement(
            @Valid @RequestBody EnregistrerPaiementRequest request) {
        return ResponseEntity.status(201).body(paiementService.enregistrerPaiement(request));
    }

    @GetMapping("/a-effectuer")
    @PreAuthorize("hasAnyRole('AGENT_PAIEMENT', 'GERANT')")
    public ResponseEntity<List<PaiementAEffectuerResponse>> reservationsImpayees() {
        return ResponseEntity.ok(paiementService.reservationsImpayees());
    }

    @GetMapping("/recus")
    @PreAuthorize("hasAnyRole('AGENT_PAIEMENT', 'GERANT')")
    public ResponseEntity<List<RecuPaiementResponse>> listerRecus() {
        return ResponseEntity.ok(paiementService.listerRecus());
    }

    @GetMapping("/recus/{id}")
    @PreAuthorize("hasAnyRole('AGENT_PAIEMENT', 'GERANT')")
    public ResponseEntity<RecuPaiementResponse> trouverRecu(@PathVariable Long id) {
        return ResponseEntity.ok(paiementService.trouverRecu(id));
    }
}
