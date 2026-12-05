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
        /** Libellé du type de la salle, ex. « Salle de réunion » (affiché dans « Mes réservations »). */
        String typeSalle,
        LocalDate date,
        LocalTime heureDebut,
        LocalTime heureFin,
        String nature,
        String libelleNature,
        int nombrePersonnes,
        boolean payee,
        BigDecimal prix,
        /** US6.1 CA4 : tarifs figés à la création/modification ; null pour les réservations
         *  antérieures à cette règle (aucun recalcul rétroactif). */
        BigDecimal tarifHoraireApplique,
        BigDecimal tarifJournalierApplique,
        /** Ex. ANNULEE / Annulée : affiché dans « Mes réservations » après une annulation. */
        String statut,
        String libelleStatut
) {
}
