package com.calmaspace.gestionsalles.dto;

import com.calmaspace.gestionsalles.model.Reservation;

import java.time.LocalDate;
import java.time.LocalTime;

public record ReservationSalleResponse(Long id, String client, String email, LocalDate date,
                                       LocalTime heureDebut, LocalTime heureFin, int nombrePersonnes,
                                       String statut) {
    public static ReservationSalleResponse from(Reservation reservation) {
        return new ReservationSalleResponse(reservation.getId(),
                reservation.getClient().getPrenom() + " " + reservation.getClient().getNom(),
                reservation.getClient().getEmail(), reservation.getDate(), reservation.getHeureDebut(),
                reservation.getHeureFin(), reservation.getNombrePersonnes(), reservation.getStatut().name());
    }
}
