package com.calmaspace.gestionsalles.exception;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * US3.1 : levée quand les données d'une nouvelle salle sont invalides.
 * Contient un message par champ en erreur (ex : "capacite" -> "La capacité est obligatoire").
 */
public class SalleInvalideException extends RuntimeException {

    private final Map<String, String> erreurs;

    public SalleInvalideException(Map<String, String> erreurs) {
        super("Données de salle invalides : " + erreurs);
        this.erreurs = Collections.unmodifiableMap(new LinkedHashMap<>(erreurs));
    }

    public Map<String, String> getErreurs() {
        return erreurs;
    }
}
