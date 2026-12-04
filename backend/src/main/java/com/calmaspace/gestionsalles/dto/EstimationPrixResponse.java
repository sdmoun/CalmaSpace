package com.calmaspace.gestionsalles.dto;

import com.calmaspace.gestionsalles.service.CalculateurPrix;

import java.math.BigDecimal;

/**
 * Prix d'une réservation calculé AVANT sa confirmation (US6.2), avec le détail du calcul (CA3).
 */
public record EstimationPrixResponse(
        Long salleId,
        /** Libellé du type de salle, ex. « Salle de réunion ». */
        String typeSalle,
        long dureeMinutes,
        BigDecimal tarifHoraire,
        BigDecimal tarifJournalier,
        BigDecimal prix,
        boolean plafondJournalierApplique
) {
    public static EstimationPrixResponse from(Long salleId, String typeSalle, CalculateurPrix.DetailPrix detail) {
        return new EstimationPrixResponse(
                salleId,
                typeSalle,
                detail.dureeMinutes(),
                detail.tarifHoraire(),
                detail.tarifJournalier(),
                detail.prix(),
                detail.plafondJournalierApplique()
        );
    }
}
