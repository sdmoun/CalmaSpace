package com.calmaspace.gestionsalles.model;

import java.util.Arrays;
import java.util.Optional;

/**
 * Types de salles disponibles dans le centre CalmaSpace.
 * C'est l'UNIQUE endroit où les types et leurs libellés sont définis :
 * les DTO et le frontend (via GET /api/salles/referentiel) réutilisent cet enum.
 */
public enum TypeSalle {
    BOX_INDIVIDUEL("Box individuel"),
    SALLE_DE_GROUPE("Salle de groupe"),
    SALLE_DE_REUNION("Salle de réunion"),
    SALLE_DE_FORMATION("Salle de formation");

    private final String libelle;

    TypeSalle(String libelle) {
        this.libelle = libelle;
    }

    /** Libellé affiché à l'utilisateur (en français). */
    public String getLibelle() {
        return libelle;
    }

    /**
     * Retrouve un type à partir de son code (ex : "SALLE_DE_REUNION").
     * Renvoie Optional.empty() si le code est absent ou inconnu, au lieu de lever une exception.
     */
    public static Optional<TypeSalle> depuisCode(String code) {
        if (code == null) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(type -> type.name().equals(code.trim()))
                .findFirst();
    }
}
