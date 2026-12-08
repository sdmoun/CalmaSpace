package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.dto.AgentReservationRequest;
import com.calmaspace.gestionsalles.dto.ClientReservationItemResponse;
import com.calmaspace.gestionsalles.dto.PlanningReservationResponse;
import com.calmaspace.gestionsalles.service.ReservationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Reservation follow-up and agent-assisted booking for AGENT_SUIVI and GERANT (GDS-51 & US5.5 CA3).
 */
@RestController
@RequestMapping("/api/suivi")
@RequiredArgsConstructor
public class SuiviController {

    private final ReservationService reservationService;

    /**
     * Planning d'une journée (aujourd'hui par défaut) ou toutes les réservations si toutes=true.
     */
    @GetMapping("/reservations")
    @PreAuthorize("hasAnyRole('AGENT_SUIVI', 'GERANT')")
    public ResponseEntity<List<PlanningReservationResponse>> suiviReservations(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long salleId,
            @RequestParam(required = false) Boolean payee,
            @RequestParam(defaultValue = "false") boolean toutes
    ) {
        LocalDate jour = toutes ? date : (date != null ? date : LocalDate.now());
        return ResponseEntity.ok(reservationService.getPlanning(jour, salleId, payee));
    }

    @PatchMapping("/reservations/{id}/confirmer")
    @PreAuthorize("hasAnyRole('AGENT_SUIVI', 'GERANT')")
    public ResponseEntity<PlanningReservationResponse> confirmerReservation(@PathVariable Long id) {
        return ResponseEntity.ok(reservationService.confirmerReservation(id));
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
