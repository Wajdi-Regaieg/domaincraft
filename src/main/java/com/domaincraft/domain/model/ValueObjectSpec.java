package com.domaincraft.domain.model;

import com.domaincraft.domain.exception.DomainException;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Immutable description of a value object: defined by its attributes, with no identity. */
public record ValueObjectSpec(ElementName name, List<Field> fields) {

    public ValueObjectSpec {
        Objects.requireNonNull(name, "name");
        fields = List.copyOf(fields == null ? List.of() : fields);
        if (fields.isEmpty()) {
            throw new DomainException("Value object " + name + " needs at least one field");
        }
        Set<FieldName> seen = new HashSet<>();
        for (Field field : fields) {
            if (!seen.add(field.name())) {
                throw new DomainException("Duplicate field '" + field.name() + "' in value object " + name);
            }
        }
    }
}
