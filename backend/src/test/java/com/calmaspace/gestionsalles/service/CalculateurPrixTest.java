package com.calmaspace.gestionsalles.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * US6.2 CA2 / CA5 : règle de calcul du prix (tarif horaire au prorata, plafonné au tarif journalier).
 */
class CalculateurPrixTest {

    private static final BigDecimal TRENTE_PAR_HEURE = new BigDecimal("30.000");
    private static final BigDecimal CENT_QUATRE_VINGTS_PAR_JOUR = new BigDecimal("180.000");

    private static CalculateurPrix.DetailPrix calculer(String debut, String fin, String horaire, String journalier) {
        return CalculateurPrix.calculer(LocalTime.parse(debut), LocalTime.parse(fin),
                new BigDecimal(horaire), new BigDecimal(journalier));
    }

    @Test
    void uneHeureEtDemie_aTrenteDinarsDeLHeure_coute45() {
        CalculateurPrix.DetailPrix detail = CalculateurPrix.calculer(
                LocalTime.of(9, 0), LocalTime.of(10, 30), TRENTE_PAR_HEURE, CENT_QUATRE_VINGTS_PAR_JOUR);

        assertThat(detail.dureeMinutes()).isEqualTo(90);
        assertThat(detail.prix()).isEqualByComparingTo("45");
        assertThat(detail.plafondJournalierApplique()).isFalse();
    }

    @Test
    void prixAuProrataDesMinutes() {
        // 50 min à 30 DT/h = 25 DT
        assertThat(calculer("09:00", "09:50", "30", "180").prix()).isEqualByComparingTo("25");
    }

    @Test
    void prixArrondiAuMillime() {
        // 20 min à 10 DT/h = 3,3333... -> 3,333 DT (3 décimales : millimes)
        CalculateurPrix.DetailPrix detail = calculer("09:00", "09:20", "10", "50");
        assertThat(detail.prix()).isEqualTo(new BigDecimal("3.333"));
    }

    @Test
    void auDelaDuTarifJournalier_lePrixEstPlafonne() {
        // 7 h à 50 DT/h = 350 DT > 300 DT/jour -> 300 DT
        CalculateurPrix.DetailPrix detail = calculer("09:00", "16:00", "50", "300");

        assertThat(detail.prixHoraire()).isEqualByComparingTo("350");
        assertThat(detail.prix()).isEqualByComparingTo("300");
        assertThat(detail.plafondJournalierApplique()).isTrue();
    }

    @Test
    void exactementEgalAuTarifJournalier_nEstPasConsidereCommePlafonne() {
        // 6 h à 50 DT/h = 300 DT = tarif journalier : prix 300, sans mention de plafond
        CalculateurPrix.DetailPrix detail = calculer("09:00", "15:00", "50", "300");

        assertThat(detail.prix()).isEqualByComparingTo("300");
        assertThat(detail.plafondJournalierApplique()).isFalse();
    }

    @Test
    void finEgaleAuDebut_pasDePrix() {
        // CA5 : jamais de faux « 0 DT »
        assertThatThrownBy(() -> calculer("10:00", "10:00", "30", "180"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("L'heure de fin doit être postérieure à l'heure de début.");
    }

    @Test
    void finAvantLeDebut_pasDePrix() {
        assertThatThrownBy(() -> calculer("11:00", "10:00", "30", "180"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void heureManquante_pasDePrix() {
        assertThatThrownBy(() -> CalculateurPrix.calculer(null, LocalTime.of(10, 0), TRENTE_PAR_HEURE, CENT_QUATRE_VINGTS_PAR_JOUR))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
