package com.calmaspace.gestionsalles.model;

/**
 * Statuts possibles d'une réservation de salle.
 */
public enum StatutReservation {
    CONFIRMEE("Confirmée"),
    EN_ATTENTE("En attente"),
    ANNULEE("Annulée");

    private final String libelle;

    StatutReservation(String libelle) {
        this.libelle = libelle;
    }

    /** Libellé affiché à l'utilisateur (en français). */
    public String getLibelle() {
        return libelle;
    }
}
