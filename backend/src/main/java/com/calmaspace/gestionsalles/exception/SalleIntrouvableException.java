package com.calmaspace.gestionsalles.exception;

/**
 * Exception levée lorsqu'une salle demandée n'existe pas en base.
 */
public class SalleIntrouvableException extends RuntimeException {

    public SalleIntrouvableException(String message) {
        super(message);
    }
}
