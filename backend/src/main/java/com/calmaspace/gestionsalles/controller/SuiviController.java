package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.dto.AgentReservationRequest;
import com.calmaspace.gestionsalles.dto.ClientReservationItemResponse;
import com.calmaspace.gestionsalles.service.ReservationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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
 * Reservation follow-up and agent-assisted booking for AGENT_SUIVI and GERANT (GDS-51 & US5.5 CA3).
 */
@RestController
@RequestMapping("/api/suivi")
@RequiredArgsConstructor
public class SuiviController {

    private final ReservationService reservationService;

    @GetMapping("/reservations")
    @PreAuthorize("hasAnyRole('AGENT_SUIVI', 'GERANT')")
    public ResponseEntity<List<String>> suiviReservations() {
        return ResponseEntity.ok(List.of());
    }

    @PostMapping("/reservations")
    @PreAuthorize("hasAnyRole('AGENT_SUIVI', 'GERANT')")
    public ResponseEntity<ClientReservationItemResponse> creerReservationParAgent(
            @Valid @RequestBody AgentReservationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reservationService.creerReservationParAgent(request));
    }

    @PutMapping("/reservations/{id}")
    @PreAuthorize("hasAnyRole('AGENT_SUIVI', 'GERANT')")
    public ResponseEntity<ClientReservationItemResponse> modifierReservationParAgent(
            @PathVariable Long id,
            @Valid @RequestBody AgentReservationRequest request
    ) {
        return ResponseEntity.ok(reservationService.modifierReservationParAgent(id, request));
    }
}
