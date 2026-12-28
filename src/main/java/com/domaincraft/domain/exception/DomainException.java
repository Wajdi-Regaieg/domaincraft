package com.domaincraft.domain.exception;

/** A business rule of the modeling context was violated. */
public class DomainException extends RuntimeException {
    public DomainException(String message) {
        super(message);
    }
}
