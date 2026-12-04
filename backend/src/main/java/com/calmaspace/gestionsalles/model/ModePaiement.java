package com.calmaspace.gestionsalles.model;

public enum ModePaiement {
    ESPECES("Espèces"),
    CARTE("Carte bancaire");

    private final String libelle;

    ModePaiement(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }
}
