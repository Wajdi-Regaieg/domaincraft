package com.domaincraft.domain.model;

import com.domaincraft.domain.exception.DomainException;

import java.util.regex.Pattern;

/** Base Java package of the generated code (e.g. com.example.library). Value object. */
public record PackageName(String value) {

    private static final Pattern PATTERN = Pattern.compile("[a-z][a-z0-9]*(\\.[a-z][a-z0-9]*)*");

    public PackageName {
        String trimmed = value == null ? null : value.trim();
        if (trimmed == null || !PATTERN.matcher(trimmed).matches()) {
            throw new DomainException("Invalid package name '" + value + "': use lowercase segments separated by dots");
        }
        for (String segment : trimmed.split("\\.")) {
            if (JavaNames.KEYWORDS.contains(segment)) {
                throw new DomainException("Package segment '" + segment + "' is a Java reserved word");
            }
        }
        value = trimmed;
    }

    @Override
    public String toString() {
        return value;
    }
}
