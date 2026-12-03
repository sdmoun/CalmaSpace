package com.calmaspace.gestionsalles.model;

/**
 * Natures possibles d'une réservation de salle.
 */
public enum NatureReservation {
    REVISION_PERSONNELLE("Révision personnelle"),
    TACHE_PERSONNELLE("Tâche personnelle"),
    REUNION("Réunion"),
    FORMATION_GROUPE("Formation de groupe");

    private final String libelle;

    NatureReservation(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }
}
