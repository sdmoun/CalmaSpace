package com.calmaspace.gestionsalles.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

public record PaiementAEffectuerResponse(Long reservationId, String clientNom, String clientEmail,
                                         String salleNom, LocalDate date, LocalTime heureDebut,
                                         LocalTime heureFin, BigDecimal montant) {
}
