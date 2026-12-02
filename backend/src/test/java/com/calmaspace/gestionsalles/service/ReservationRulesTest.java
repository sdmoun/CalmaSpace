package com.calmaspace.gestionsalles.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests unitaires purs de la règle de chevauchement (US5.3). Réservation existante de
 * référence : 10:00-12:00, battement B = 15 min, sauf indication contraire.
 */
class ReservationRulesTest {

    private static final LocalTime DEBUT_E = LocalTime.of(10, 0);
    private static final LocalTime FIN_E = LocalTime.of(12, 0);
    private static final long BATTEMENT = 15;

    @ParameterizedTest(name = "{0}-{1} -> chevauche={2} ({3})")
    @CsvSource({
            "11:00, 13:00, true,  chevauchement direct",
            "09:00, 10:30, true,  chevauche le debut",
            "10:30, 11:30, true,  incluse dans l existante",
            "09:00, 13:00, true,  englobe l existante",
            "10:00, 12:00, true,  creneau identique",
            "12:05, 13:00, true,  dans le battement apres",
            "09:00, 09:50, true,  dans le battement avant",
            "12:15, 13:00, false, commence pile a la fin du battement (CA4)",
            "09:00, 09:45, false, finit pile au debut du battement",
            "14:00, 15:00, false, aucun lien",
    })
    void chevauche_avecBattementDe15Minutes(
            String debutN, String finN, boolean attendu, String raison
    ) {
        boolean resultat = ReservationRules.chevauche(
                LocalTime.parse(debutN), LocalTime.parse(finN), DEBUT_E, FIN_E, BATTEMENT);

        assertThat(resultat).as(raison).isEqualTo(attendu);
    }

    @Test
    void chevauche_sansBattement_creneauAdjacentEstAccepte() {
        // B = 0 : un créneau qui commence exactement à la fin de l'existante est accepté.
        boolean resultat = ReservationRules.chevauche(
                LocalTime.of(12, 0), LocalTime.of(13, 0), DEBUT_E, FIN_E, 0);

        assertThat(resultat).isFalse();
    }
}
