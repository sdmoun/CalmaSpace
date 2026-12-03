package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.model.Salle;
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

    /** Message commun au formulaire, à la validation du DTO et au service (US5.4 CA3). */
    public static final String MESSAGE_NOMBRE_PERSONNES_INVALIDE =
            "Le nombre de participants doit être un entier supérieur ou égal à 1.";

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

    /**
     * Valide le nombre de participants d'une réservation (US5.4) :
     * <ul>
     *   <li>CA3 : au moins 1 participant ;</li>
     *   <li>CA2 : pas plus que la capacité de la salle (égalité acceptée), avec la capacité
     *       rappelée dans le message pour que le client sache combien de personnes la salle accepte.</li>
     * </ul>
     * Le contrôle « entier » est fait plus tôt : un nombre décimal (ex. 2.5) est refusé dès la
     * lecture du JSON (voir {@code spring.jackson.deserialization.accept-float-as-int=false}).
     */
    public void validerNombrePersonnes(int nombrePersonnes, Salle salle) {
        if (nombrePersonnes < 1) {
            throw new IllegalArgumentException(MESSAGE_NOMBRE_PERSONNES_INVALIDE);
        }
        if (nombrePersonnes > salle.getCapacite()) {
            throw new IllegalArgumentException(
                    "Le nombre de participants (" + nombrePersonnes + ") dépasse la capacité de la salle "
                            + salle.getNom() + " : " + salle.getCapacite() + " "
                            + (salle.getCapacite() > 1 ? "personnes" : "personne") + " maximum."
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
