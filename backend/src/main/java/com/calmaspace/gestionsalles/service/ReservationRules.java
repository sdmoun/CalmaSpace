package com.calmaspace.gestionsalles.service;

import java.time.LocalTime;

/**
 * Règle métier pure de détection de chevauchement entre deux créneaux sur la même salle,
 * temps de battement compris (US5.3).
 */
public final class ReservationRules {

    private ReservationRules() {
    }

    /**
     * Indique si le nouveau créneau [debutN, finN[ est en conflit avec un créneau existant
     * [debutE, finE[, en tenant compte d'un temps de battement appliqué une seule fois entre
     * les deux réservations (pas doublé) : l'écart minimum entre la fin de l'une et le début
     * de l'autre doit être égal à {@code battementMinutes}.
     *
     * <p>Intervalles semi-ouverts [début, fin[, inégalités strictes : une réservation qui
     * commence exactement à la fin du battement de la précédente est acceptée (CA4).
     */
    public static boolean chevauche(
            LocalTime debutN,
            LocalTime finN,
            LocalTime debutE,
            LocalTime finE,
            long battementMinutes
    ) {
        return debutN.isBefore(finE.plusMinutes(battementMinutes))
                && finN.isAfter(debutE.minusMinutes(battementMinutes));
    }
}
