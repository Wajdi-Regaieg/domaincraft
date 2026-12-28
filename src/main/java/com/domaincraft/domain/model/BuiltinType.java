package com.domaincraft.domain.model;

import java.util.Optional;

/** Basic types a field can have. */
public enum BuiltinType {
    STRING("String", null),
    INTEGER("Integer", null),
    LONG("Long", null),
    BOOLEAN("Boolean", null),
    DECIMAL("BigDecimal", "java.math.BigDecimal"),
    DATE("LocalDate", "java.time.LocalDate"),
    INSTANT("Instant", "java.time.Instant"),
    UUID("UUID", "java.util.UUID");

    private final String javaType;
    private final String importName;

    BuiltinType(String javaType, String importName) {
        this.javaType = javaType;
        this.importName = importName;
    }

    public String javaType() {
        return javaType;
    }

    public Optional<String> importName() {
        return Optional.ofNullable(importName);
    }
}
