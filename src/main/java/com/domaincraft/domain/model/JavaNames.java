package com.domaincraft.domain.model;

import java.util.Set;

/** Names that cannot be used because the generated Java code would not compile. */
final class JavaNames {

    static final Set<String> KEYWORDS = Set.of(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const",
            "continue", "default", "do", "double", "else", "enum", "extends", "final", "finally", "float",
            "for", "goto", "if", "implements", "import", "instanceof", "int", "interface", "long", "native",
            "new", "package", "private", "protected", "public", "return", "short", "static", "strictfp",
            "super", "switch", "synchronized", "this", "throw", "throws", "transient", "try", "void",
            "volatile", "while", "true", "false", "null", "var", "record", "yield", "sealed", "permits");

    static final Set<String> OBJECT_METHODS = Set.of(
            "hashCode", "toString", "equals", "getClass", "wait", "notify", "notifyAll", "clone", "finalize");

    static final Set<String> RESERVED_TYPES = Set.of(
            "DomainEvent", "Objects", "List", "String", "Optional", "UUID", "Instant", "LocalDate",
            "BigDecimal", "Integer", "Long", "Boolean", "Object", "Record", "Override");

    private JavaNames() {
    }
}
