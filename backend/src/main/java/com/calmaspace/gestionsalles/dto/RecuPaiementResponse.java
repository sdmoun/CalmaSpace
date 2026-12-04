package com.calmaspace.gestionsalles.dto;

import com.calmaspace.gestionsalles.model.RecuPaiement;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record RecuPaiementResponse(Long id, String numero, LocalDateTime dateEmission,
                                   String clientNom, String clientEmail, String salleNom,
                                   LocalDate dateReservation, LocalTime heureDebut, LocalTime heureFin,
                                   BigDecimal montant, String modePaiement) {
    public static RecuPaiementResponse from(RecuPaiement recu) {
        return new RecuPaiementResponse(recu.getId(), recu.getNumero(), recu.getDateEmission(),
                recu.getClientNom(), recu.getClientEmail(), recu.getSalleNom(), recu.getDateReservation(),
                recu.getHeureDebut(), recu.getHeureFin(), recu.getMontant(),
                recu.getModePaiement().getLibelle());
    }
}
