package com.domaincraft.domain.model;

import com.domaincraft.domain.exception.DomainException;

import java.util.regex.Pattern;

/**
 * Name of an aggregate, entity, value object or domain event (PascalCase).
 * It is a term of the ubiquitous language, so it must also be a valid Java type name.
 */
public record ElementName(String value) {

    private static final Pattern PATTERN = Pattern.compile("[A-Z][A-Za-z0-9]{0,59}");

    public ElementName {
        String trimmed = value == null ? null : value.trim();
        if (trimmed == null || !PATTERN.matcher(trimmed).matches()) {
            throw new DomainException("Invalid element name '" + value
                    + "': use PascalCase (letters and digits, starts with an uppercase letter, max 60 characters)");
        }
        if (JavaNames.RESERVED_TYPES.contains(trimmed)) {
            throw new DomainException("'" + trimmed + "' is reserved (it would clash with a Java or generated type)");
        }
        value = trimmed;
    }

    @Override
    public String toString() {
        return value;
    }
}
