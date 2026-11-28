package com.calmaspace.gestionsalles.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Reservation follow-up is reserved for AGENT_SUIVI and GERANT (GDS-51 CA1/CA2/CA4).
 */
@RestController
@RequestMapping("/api/suivi")
public class SuiviController {

    @GetMapping("/reservations")
    @PreAuthorize("hasAnyRole('AGENT_SUIVI', 'GERANT')")
    public ResponseEntity<List<String>> suiviReservations() {
        return ResponseEntity.ok(List.of());
    }
}
