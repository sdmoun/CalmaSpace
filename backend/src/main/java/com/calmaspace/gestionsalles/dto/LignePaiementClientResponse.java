package com.calmaspace.gestionsalles.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Une ligne de la page « Mes paiements » (US6.6) : soit un paiement effectué (avec son reçu),
 * soit une réservation pas encore payée (CA6 : champs du reçu à null, pas de bouton de reçu).
 *
 * @param montant      montant payé (paiement effectué) ou prix à payer (non payée) ;
 *                     null si aucun tarif n'est configuré pour la salle
 * @param recuId       identifiant du reçu, null si non payée
 * @param numeroRecu   numéro du reçu (ex. REC-20261204-AB12CD34), null si non payée
 * @param datePaiement date d'émission du reçu, null si non payée
 * @param modePaiement libellé du mode de paiement (ex. « Espèces »), null si non payée
 */
public record LignePaiementClientResponse(
        Long reservationId,
        String salleNom,
        LocalDate dateReservation,
        LocalTime heureDebut,
        LocalTime heureFin,
        BigDecimal montant,
        boolean payee,
        Long recuId,
        String numeroRecu,
        LocalDateTime datePaiement,
        String modePaiement
) {
}
