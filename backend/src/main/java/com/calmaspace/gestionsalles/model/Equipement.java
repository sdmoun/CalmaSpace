package com.calmaspace.gestionsalles.model;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * Liste FERMÉE des équipements qu'une salle peut proposer (US3.1 / GDS-69).
 * C'est l'unique endroit où cette liste est définie : pour ajouter un équipement,
 * il suffit d'ajouter une ligne ici (le formulaire du gérant la récupère via l'API).
 *
 * En base, la table salle_equipement stocke le LIBELLÉ (ex : "Tableau blanc"),
 * ce qui reste compatible avec les salles déjà enregistrées.
 */
public enum Equipement {
    ECRAN("Écran"),
    ECRAN_TV("Écran TV"),
    PRISE_USB_C("Prise USB-C"),
    CASQUE_AUDIO("Casque audio"),
    TABLEAU_BLANC("Tableau blanc"),
    VIDEOPROJECTEUR("Vidéoprojecteur"),
    VISIOCONFERENCE("Visioconférence"),
    MICRO("Micro"),
    WIFI_FIBRE("Wi-Fi fibre");

    private final String libelle;

    Equipement(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }

    /**
     * Retrouve un équipement à partir de son libellé, sans tenir compte de la casse
     * ni des espaces autour. Renvoie Optional.empty() pour un libellé inconnu.
     */
    public static Optional<Equipement> depuisLibelle(String libelle) {
        if (libelle == null) {
            return Optional.empty();
        }
        String recherche = libelle.trim().toLowerCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(eq -> eq.libelle.toLowerCase(Locale.ROOT).equals(recherche))
                .findFirst();
    }
}
