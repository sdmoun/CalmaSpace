package com.calmaspace.gestionsalles.controller;

import com.calmaspace.gestionsalles.dto.OccupationSalleResponse;
import com.calmaspace.gestionsalles.dto.SalleResponse;
import com.calmaspace.gestionsalles.service.OccupationSalleService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Expose l'occupation journalière des salles actives pour repérer les créneaux libres (US4.4).
 */
@RestController
@RequestMapping("/api/salles")
@RequiredArgsConstructor
public class OccupationSalleController {

    private final OccupationSalleService occupationSalleService;

    @GetMapping("/actives")
    @PreAuthorize("hasAnyRole('CLIENT', 'AGENT_SUIVI', 'GERANT')")
    public ResponseEntity<List<SalleResponse>> listerSallesActives() {
        List<SalleResponse> salles = occupationSalleService.listerSallesActives().stream()
                .map(SalleResponse::from)
                .toList();
        return ResponseEntity.ok(salles);
    }

    @GetMapping("/{id}/occupation")
    @PreAuthorize("hasAnyRole('CLIENT', 'AGENT_SUIVI', 'GERANT')")
    public ResponseEntity<OccupationSalleResponse> getOccupationJournaliere(
            @PathVariable Long id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(occupationSalleService.calculerOccupation(id, date));
    }
}
