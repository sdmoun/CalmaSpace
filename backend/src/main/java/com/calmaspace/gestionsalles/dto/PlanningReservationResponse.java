package com.calmaspace.gestionsalles.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Ligne du planning du jour vu par l'agent de suivi (US5.4 CA4) :
 * une réservation avec sa salle, son créneau, sa nature, le client et le nombre de participants.
 */
public record PlanningReservationResponse(
        Long id,
        Long salleId,
        String salleNom,
        int salleCapacite,
        LocalDate date,
        LocalTime heureDebut,
        LocalTime heureFin,
        String nature,
        String libelleNature,
        int nombrePersonnes,
        String client,
        // US5.10 : nécessaires pour que l'agent modifie la réservation depuis le planning
        // (l'API de modification attend l'email du client ; le type filtre les natures possibles)
        String clientEmail,
        String typeSalle,
        // Une réservation payée n'est plus modifiable : le planning masque alors le bouton « Modifier »
        boolean payee,
        /** US6.1 CA4 : tarifs figés à la création/modification ; null pour les réservations
         *  antérieures à cette règle (aucun recalcul rétroactif). */
        BigDecimal tarifHoraireApplique,
        BigDecimal tarifJournalierApplique,
        String statut,
        String libelleStatut
) {
}
