package com.domaincraft.domain.model;

import com.domaincraft.domain.exception.DomainException;

/** A business rule that an aggregate must keep true at all times, written in the ubiquitous language. */
public record Invariant(String description) {

    public Invariant {
        String trimmed = description == null ? "" : description.trim();
        if (trimmed.isEmpty() || trimmed.length() > 300) {
            throw new DomainException("An invariant needs a description (1 to 300 characters)");
        }
        description = trimmed;
    }
}
