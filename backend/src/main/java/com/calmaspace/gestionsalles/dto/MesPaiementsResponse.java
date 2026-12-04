package com.calmaspace.gestionsalles.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Page « Mes paiements » (US6.6) : le total déjà payé (CA2) et les lignes
 * (réservations non payées d'abord, puis paiements du plus récent au plus ancien).
 */
public record MesPaiementsResponse(
        BigDecimal totalPaye,
        List<LignePaiementClientResponse> lignes
) {
}
