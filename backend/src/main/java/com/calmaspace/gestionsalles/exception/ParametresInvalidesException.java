package com.calmaspace.gestionsalles.exception;

import java.util.Map;

/**
 * Levée quand les paramètres d'exploitation soumis sont incohérents entre eux (ex : fermeture
 * avant ou égale à l'ouverture), une règle qui porte sur plusieurs champs à la fois et ne peut
 * donc pas être exprimée par une simple annotation de validation sur un champ (US5.1 CA2).
 */
public class ParametresInvalidesException extends RuntimeException {

    private final Map<String, String> fields;

    public ParametresInvalidesException(Map<String, String> fields) {
        super("Paramètres invalides");
        this.fields = fields;
    }

    public Map<String, String> getFields() {
        return fields;
    }
}
