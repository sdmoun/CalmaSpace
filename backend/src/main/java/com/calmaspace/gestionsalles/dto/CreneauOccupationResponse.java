package com.calmaspace.gestionsalles.dto;

import java.time.LocalTime;

/**
 * Représente un créneau sur la journée d'une salle sans aucune donnée personnelle client (US4.4 T4.4.5).
 */
public record CreneauOccupationResponse(
        LocalTime heureDebut,
        LocalTime heureFin,
        StatutCreneauOccupation statut
) {
    public enum StatutCreneauOccupation {
        LIBRE,
        OCCUPE,
        INDISPONIBLE_HORS_OUVERTURE
    }
}
