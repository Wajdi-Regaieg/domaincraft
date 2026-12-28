package com.domaincraft.domain.model;

import java.util.Objects;

/** A named, typed attribute. Value object. */
public record Field(FieldName name, FieldType type) {

    public Field {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
    }

    public static Field of(String name, FieldType type) {
        return new Field(new FieldName(name), type);
    }

    public static Field of(String name, BuiltinType type) {
        return new Field(new FieldName(name), FieldType.builtin(type));
    }
}
