package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.dto.ClientReservationItemResponse;
import com.calmaspace.gestionsalles.dto.ClientReservationsResponse;
import com.calmaspace.gestionsalles.dto.EstimationPrixResponse;
import com.calmaspace.gestionsalles.dto.ReservationRequest;
import com.calmaspace.gestionsalles.service.ReservationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalTime;

/**
 * Expose les opérations de réservation du client authentifié (US5.5 & US5.6).
 */
@RestController
@RequestMapping("/api/reservations")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService reservationService;

    @GetMapping("/me")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ClientReservationsResponse> getMesReservations(Authentication authentication) {
        return ResponseEntity.ok(reservationService.getMesReservations(authentication.getName()));
    }

    /**
     * US6.2 : prix de la réservation avant de la confirmer.
     * Ex. GET /api/reservations/estimation-prix?salleId=4&heureDebut=09:00&heureFin=10:30
     */
    @GetMapping("/estimation-prix")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<EstimationPrixResponse> estimerPrix(
            @RequestParam Long salleId,
            @RequestParam LocalTime heureDebut,
            @RequestParam LocalTime heureFin
    ) {
        return ResponseEntity.ok(reservationService.estimerPrix(salleId, heureDebut, heureFin));
    }

    @PostMapping
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ClientReservationItemResponse> creerReservation(
            Authentication authentication,
            @Valid @RequestBody ReservationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reservationService.creerReservationClient(authentication.getName(), request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ClientReservationItemResponse> modifierReservation(
            @PathVariable Long id,
            Authentication authentication,
            @Valid @RequestBody ReservationRequest request
    ) {
        return ResponseEntity.ok(
                reservationService.modifierReservationClient(id, authentication.getName(), request)
        );
    }

    /**
     * Annule une réservation du client authentifié (si elle n'est pas déjà payée, commencée ou passée).
     */
    @PatchMapping("/{id}/annulation")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ClientReservationItemResponse> annulerReservation(
            @PathVariable Long id,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                reservationService.annulerReservationClient(id, authentication.getName())
        );
    }
}
