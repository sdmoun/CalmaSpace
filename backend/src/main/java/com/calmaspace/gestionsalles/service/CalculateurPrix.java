package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.model.TarifSalle;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalTime;

/**
 * Règle de calcul du prix d'une réservation (US6.2 CA2), écrite UNE seule fois :
 * elle sert au prix affiché avant confirmation, au prix des réservations enregistrées
 * et au montant demandé par l'agent de paiement (CA4 : les trois sont donc identiques).
 *
 * <p>Prix = tarif horaire × durée (au prorata des minutes), plafonné au tarif journalier.
 * Exemple : 1 h 30 en salle de réunion à 30 DT/h = 45 DT.
 *
 * <p>Classe sans état ni base de données : facile à tester avec des valeurs fixes.
 */
public final class CalculateurPrix {

    /** Le dinar tunisien se compte en millimes : 3 décimales. */
    private static final int DECIMALES = 3;

    private CalculateurPrix() {
    }

    /**
     * Détail du calcul, renvoyé tel quel au client pour qu'il comprenne son prix (CA3).
     *
     * @param dureeMinutes              durée de la réservation
     * @param tarifHoraire              tarif horaire du type de salle
     * @param tarifJournalier           tarif journalier du type de salle (le plafond)
     * @param prixHoraire               tarif horaire × durée, avant plafond
     * @param prix                      prix final à payer
     * @param plafondJournalierApplique true si le prix a été ramené au tarif journalier
     */
    public record DetailPrix(
            long dureeMinutes,
            BigDecimal tarifHoraire,
            BigDecimal tarifJournalier,
            BigDecimal prixHoraire,
            BigDecimal prix,
            boolean plafondJournalierApplique
    ) {
    }

    public static DetailPrix calculer(LocalTime heureDebut, LocalTime heureFin, TarifSalle tarif) {
        return calculer(heureDebut, heureFin, tarif.getTarifHoraire(), tarif.getTarifJournalier());
    }

    public static DetailPrix calculer(
            LocalTime heureDebut,
            LocalTime heureFin,
            BigDecimal tarifHoraire,
            BigDecimal tarifJournalier
    ) {
        if (heureDebut == null || heureFin == null || !heureFin.isAfter(heureDebut)) {
            // CA5 : pas de prix pour un créneau invalide (jamais de faux « 0 DT »)
            throw new IllegalArgumentException("L'heure de fin doit être postérieure à l'heure de début.");
        }
        long minutes = Duration.between(heureDebut, heureFin).toMinutes();

        // Au prorata des minutes : tarif × minutes / 60 (multiplier AVANT de diviser pour garder la précision)
        BigDecimal prixHoraire = tarifHoraire
                .multiply(BigDecimal.valueOf(minutes))
                .divide(BigDecimal.valueOf(60), DECIMALES, RoundingMode.HALF_UP);

        // Plafond : jamais plus que le tarif journalier (prix égal au plafond -> pas « plafonné »)
        boolean plafonne = tarifJournalier != null && prixHoraire.compareTo(tarifJournalier) > 0;
        BigDecimal prix = plafonne
                ? tarifJournalier.setScale(DECIMALES, RoundingMode.HALF_UP)
                : prixHoraire;

        return new DetailPrix(minutes, tarifHoraire, tarifJournalier, prixHoraire, prix, plafonne);
    }
}
