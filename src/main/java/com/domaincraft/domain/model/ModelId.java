package com.domaincraft.domain.model;

import java.util.Objects;
import java.util.UUID;

/** Identity of a {@link ContextModel}. Value object. */
public record ModelId(UUID value) {

    public ModelId {
        Objects.requireNonNull(value, "ModelId value is required");
    }

    public static ModelId newId() {
        return new ModelId(UUID.randomUUID());
    }

    public static ModelId of(String text) {
        return new ModelId(UUID.fromString(text));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
