package com.domaincraft.domain.model;

import com.domaincraft.domain.exception.DomainException;

/** Human readable name of the bounded context being modeled. Value object. */
public record ContextName(String value) {

    public ContextName {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.isEmpty() || trimmed.length() > 80) {
            throw new DomainException("A context name is required (1 to 80 characters)");
        }
        value = trimmed;
    }

    @Override
    public String toString() {
        return value;
    }
}
