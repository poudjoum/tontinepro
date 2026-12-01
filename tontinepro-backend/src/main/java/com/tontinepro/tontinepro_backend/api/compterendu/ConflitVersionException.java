package com.tontinepro.tontinepro_backend.api.compterendu;

/** Le compte rendu a été enregistré par quelqu'un d'autre depuis son ouverture. */
public class ConflitVersionException extends RuntimeException {
    public ConflitVersionException(String message) {
        super(message);
    }
}
