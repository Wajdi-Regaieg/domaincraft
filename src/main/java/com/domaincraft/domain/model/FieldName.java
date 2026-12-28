package com.domaincraft.domain.model;

import com.domaincraft.domain.exception.DomainException;

import java.util.regex.Pattern;

/** Name of a field (camelCase). Value object. */
public record FieldName(String value) {

    private static final Pattern PATTERN = Pattern.compile("[a-z][A-Za-z0-9]{0,59}");

    public FieldName {
        String trimmed = value == null ? null : value.trim();
        if (trimmed == null || !PATTERN.matcher(trimmed).matches()) {
            throw new DomainException("Invalid field name '" + value
                    + "': use camelCase (starts with a lowercase letter, max 60 characters)");
        }
        if (JavaNames.KEYWORDS.contains(trimmed) || JavaNames.OBJECT_METHODS.contains(trimmed)) {
            throw new DomainException("'" + trimmed + "' cannot be used as a field name (Java reserved word or Object method)");
        }
        value = trimmed;
    }

    @Override
    public String toString() {
        return value;
    }
}
