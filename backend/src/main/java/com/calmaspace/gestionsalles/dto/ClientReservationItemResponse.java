package com.calmaspace.gestionsalles.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Représentation d'une réservation avec ses informations principales et son prix estimé (US5.2 & US5.6).
 */
public record ClientReservationItemResponse(
        Long id,
        Long salleId,
        String salleNom,
        LocalDate date,
        LocalTime heureDebut,
        LocalTime heureFin,
        String nature,
        String libelleNature,
        int nombrePersonnes,
        boolean payee,
        BigDecimal prix
) {
}
