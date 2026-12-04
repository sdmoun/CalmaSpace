package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.dto.CreerSalleRequest;
import com.calmaspace.gestionsalles.dto.ReferentielSalleResponse;
import com.calmaspace.gestionsalles.dto.SalleRequest;
import com.calmaspace.gestionsalles.dto.SalleDetailsResponse;
import com.calmaspace.gestionsalles.dto.SalleResponse;
import com.calmaspace.gestionsalles.dto.ChangeSalleStatusResponse;
import com.calmaspace.gestionsalles.dto.ChangeSalleStatusRequest;
import com.calmaspace.gestionsalles.dto.ReservationSalleResponse;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.service.SalleService;
import com.calmaspace.gestionsalles.service.SalleValidator;
import com.calmaspace.gestionsalles.service.TarifService;
import jakarta.validation.Valid;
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
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Contrôleur REST de gestion et de recherche des salles.
 */
@RestController
@RequestMapping("/api/salles")
public class SalleController {

    private final SalleService salleService;
    private final TarifService tarifService;

    public SalleController(SalleService salleService, TarifService tarifService) {
        this.salleService = salleService;
        this.tarifService = tarifService;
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
     * Recherche les salles disponibles selon la date, le créneau et le nombre de personnes,
     * avec filtrage optionnel par type de salle et/ou par équipements.
     */
    @GetMapping("/disponibles")
    @PreAuthorize("hasAnyRole('CLIENT', 'AGENT_SUIVI', 'GERANT')")
    public ResponseEntity<List<SalleResponse>> searchDisponibles(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime heureDebut,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime heureFin,
            @RequestParam int personnes,
            @RequestParam(required = false) TypeSalle type,
            @RequestParam(required = false) List<String> equipements
    ) {
        List<SalleResponse> salles = salleService
                .rechercherDisponibles(date, heureDebut, heureFin, personnes, type, equipements)
                .stream()
                .map(SalleResponse::from)
                .toList();
        return ResponseEntity.ok(salles);
    }

    /**
     * Retourne la liste des équipements distincts disponibles sur les salles actives.
     */
    @GetMapping("/equipements")
    @PreAuthorize("hasAnyRole('CLIENT', 'AGENT_SUIVI', 'GERANT')")
    public ResponseEntity<List<String>> listEquipements() {
        return ResponseEntity.ok(salleService.listerEquipementsDisponibles());
    }

    /**
     * US3.1 / GDS-69 : types de salles et équipements possibles, pour le formulaire d'ajout.
     */
    @GetMapping("/referentiel")
    @PreAuthorize("hasRole('GERANT')")
    public ResponseEntity<ReferentielSalleResponse> getReferentiel() {
        return ResponseEntity.ok(ReferentielSalleResponse.depuisEnums());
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
     * Retourne les détails d'une salle active consultable par un client.
     */
    @GetMapping("/{id}/details")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<SalleDetailsResponse> getSalleDetails(@PathVariable Long id) {
        Salle salle = salleService.trouverDetailsActifs(id);
        return ResponseEntity.ok(SalleDetailsResponse.from(
                salle, tarifService.trouverParType(salle.getType())
        ));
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

    @PatchMapping("/{id}/statut")
    @PreAuthorize("hasRole('GERANT')")
    public ResponseEntity<ChangeSalleStatusResponse> changerStatut(
            @PathVariable Long id, @RequestBody ChangeSalleStatusRequest request) {
        List<ReservationSalleResponse> reservations = request.active()
                ? List.of() : salleService.reservationsFuturesConfirmees(id);
        if (!request.active() && !request.confirmerReservationsFutures() && !reservations.isEmpty()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(new ChangeSalleStatusResponse(true, true, reservations));
        }
        Salle salle = salleService.changerStatut(id, request.active());
        return ResponseEntity.ok(new ChangeSalleStatusResponse(salle.isActive(), false, reservations));
    }

    @GetMapping("/{id}/reservations-futures")
    @PreAuthorize("hasRole('GERANT')")
    public ResponseEntity<List<ReservationSalleResponse>> reservationsFutures(@PathVariable Long id) {
        return ResponseEntity.ok(salleService.reservationsFuturesConfirmees(id));
    }

    /**
     * US3.1 : ajout d'une salle par le gérant.
     * La validation a lieu ICI, avant le service : une donnée invalide n'atteint jamais la base.
     */
    @PostMapping
    @PreAuthorize("hasRole('GERANT')")
    public ResponseEntity<SalleResponse> createSalle(@RequestBody CreerSalleRequest request) {
        SalleValidator.SalleValidee donnees = SalleValidator.valider(request);
        Salle creee = salleService.creer(donnees);

        // 201 Created + en-tête Location indiquant l'URL de la nouvelle salle
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(creee.getId())
                .toUri();
        return ResponseEntity.created(location).body(SalleResponse.from(creee));
    }
}
