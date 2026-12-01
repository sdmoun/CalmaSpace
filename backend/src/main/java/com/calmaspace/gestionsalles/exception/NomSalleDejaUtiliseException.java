package com.calmaspace.gestionsalles.exception;

/**
 * Exception levée lorsqu'une autre salle porte déjà le même nom.
 */
public class NomSalleDejaUtiliseException extends RuntimeException {

    public NomSalleDejaUtiliseException(String message) {
        super(message);
    }
}
