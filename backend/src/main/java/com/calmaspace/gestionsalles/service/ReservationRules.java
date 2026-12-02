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
        return debutN.isBefore(ajouterSansDepasserMinuit(finE, battementMinutes))
                && finN.isAfter(soustraireSansPasserAvantMinuit(debutE, battementMinutes));
    }

    /**
     * Ajoute des minutes à une heure sans jamais boucler sur le jour suivant : au-delà de
     * 23:59:59, le résultat est plafonné à la fin de la journée. Une réservation étant toujours
     * bornée à une seule date, {@code LocalTime.plusMinutes} boucleraît sinon vers 00:xx et
     * ferait passer une heure de fin de soirée pour "plus tôt" qu'une heure de début de matinée
     * lors de la comparaison (ex. 23:50 + 15 min = 00:05 au lieu de rester en fin de journée).
     */
    static LocalTime ajouterSansDepasserMinuit(LocalTime heure, long minutes) {
        long secondesTotales = heure.toSecondOfDay() + minutes * 60;
        long secondesParJour = 24L * 60 * 60;
        if (secondesTotales >= secondesParJour) {
            // 23:59:59 à la seconde (sans nanosecondes) : LocalTime.MAX (23:59:59.999999999)
            // peut être arrondi à 00:00:00 par certains pilotes JDBC lors de la liaison à une
            // colonne TIME(0), ce qui reproduirait le même bug de bouclage qu'on corrige ici.
            return LocalTime.of(23, 59, 59);
        }
        return heure.plusMinutes(minutes);
    }

    /**
     * Symétrique de {@link #ajouterSansDepasserMinuit} : plafonne à 00:00 au lieu de boucler
     * sur la veille.
     */
    static LocalTime soustraireSansPasserAvantMinuit(LocalTime heure, long minutes) {
        long secondesTotales = heure.toSecondOfDay() - minutes * 60;
        if (secondesTotales < 0) {
            return LocalTime.MIDNIGHT;
        }
        return heure.minusMinutes(minutes);
    }
}
