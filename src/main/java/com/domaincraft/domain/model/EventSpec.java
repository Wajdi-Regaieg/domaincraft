package com.domaincraft.domain.model;

import com.domaincraft.domain.exception.DomainException;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Immutable description of a domain event: a business fact emitted by one aggregate. */
public record EventSpec(ElementName name, ElementName emittedBy, List<Field> fields) {

    public EventSpec {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(emittedBy, "emittedBy");
        fields = List.copyOf(fields == null ? List.of() : fields);
        Set<FieldName> seen = new HashSet<>();
        for (Field field : fields) {
            if (!seen.add(field.name())) {
                throw new DomainException("Duplicate field '" + field.name() + "' in event " + name);
            }
        }
    }
}
