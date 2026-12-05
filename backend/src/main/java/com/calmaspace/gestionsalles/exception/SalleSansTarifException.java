package com.calmaspace.gestionsalles.exception;

/**
 * US6.1 CA3 : levée quand on essaie de réserver une salle dont le type n'a aucun tarif configuré.
 * Distincte de {@link TarifIntrouvableException} (404, utilisée pour l'estimation de prix) :
 * ici on refuse carrément la réservation, donc 400.
 */
public class SalleSansTarifException extends RuntimeException {

    public SalleSansTarifException(String message) {
        super(message);
    }
}
