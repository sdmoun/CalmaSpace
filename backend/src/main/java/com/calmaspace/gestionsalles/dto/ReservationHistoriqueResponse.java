package com.calmaspace.gestionsalles.dto;

import com.calmaspace.gestionsalles.model.Reservation;

import java.time.LocalDate;
import java.time.LocalTime;

public record ReservationHistoriqueResponse(Long id, String salle, LocalDate date, LocalTime heureDebut,
                                             LocalTime heureFin, int nombrePersonnes, String statut) {
    public static ReservationHistoriqueResponse from(Reservation reservation) {
        return new ReservationHistoriqueResponse(reservation.getId(), reservation.getSalle().getNom(),
                reservation.getDate(), reservation.getHeureDebut(), reservation.getHeureFin(),
                reservation.getNombrePersonnes(), reservation.getStatut().name());
    }
}
