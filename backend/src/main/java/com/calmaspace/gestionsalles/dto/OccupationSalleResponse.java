package com.calmaspace.gestionsalles.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Occupation journalière d'une salle (US4.4).
 */
public record OccupationSalleResponse(
        Long salleId,
        String salleNom,
        LocalDate date,
        LocalTime heureOuverture,
        LocalTime heureFermeture,
        List<CreneauOccupationResponse> creneaux
) {
}
