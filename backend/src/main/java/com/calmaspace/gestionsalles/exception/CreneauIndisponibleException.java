package com.calmaspace.gestionsalles.exception;

/**
 * Levée lorsqu'une réservation chevauche un créneau déjà occupé sur la même salle (US5.2 CA3).
 */
public class CreneauIndisponibleException extends RuntimeException {
    public CreneauIndisponibleException(String message) {
        super(message);
    }
}
