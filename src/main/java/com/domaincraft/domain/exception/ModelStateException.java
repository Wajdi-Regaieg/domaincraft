package com.domaincraft.domain.exception;

/** The requested operation is not allowed in the current status of the model. */
public class ModelStateException extends DomainException {
    public ModelStateException(String message) {
        super(message);
    }
}
