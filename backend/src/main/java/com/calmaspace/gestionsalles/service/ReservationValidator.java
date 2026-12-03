package com.calmaspace.gestionsalles.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalTime;

/**
 * Validateur unique des règles de créneau horaire d'une réservation (US5.5).
 * Partagé par tous les parcours de création et modification (client et agent de suivi).
 */
@Component
public class ReservationValidator {

    private final long dureeMaxMinutes;

    public ReservationValidator(@Value("${app.reservation.duree-max-minutes:120}") long dureeMaxMinutes) {
        if (dureeMaxMinutes <= 0) {
            throw new IllegalArgumentException("La durée maximale configurée doit être strictement positive.");
        }
        this.dureeMaxMinutes = dureeMaxMinutes;
    }

    public long getDureeMaxMinutes() {
        return dureeMaxMinutes;
    }

    /**
     * Valide que l'heure de fin est postérieure à l'heure de début (CA4)
     * et que la durée ne dépasse pas la limite configurée (CA1, CA2).
     */
    public void validerCreneau(LocalTime heureDebut, LocalTime heureFin) {
        if (heureDebut == null || heureFin == null) {
            throw new IllegalArgumentException("Les heures de début et de fin sont obligatoires.");
        }
        if (!heureFin.isAfter(heureDebut)) {
            throw new IllegalArgumentException("L'heure de fin doit être postérieure à l'heure de début.");
        }

        long dureeMinutes = Duration.between(heureDebut, heureFin).toMinutes();
        if (dureeMinutes > dureeMaxMinutes) {
            throw new IllegalArgumentException(
                    "La durée maximale d'une réservation est de " + formaterDuree(dureeMaxMinutes) + "."
            );
        }
    }

    private String formaterDuree(long minutes) {
        if (minutes % 60 == 0) {
            return (minutes / 60) + " h";
        }
        return minutes + " min";
    }
}
