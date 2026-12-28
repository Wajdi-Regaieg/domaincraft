package com.domaincraft.domain.model;

import com.domaincraft.domain.exception.DomainException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable description of an entity of the modeled context. An entity is defined by its identity,
 * so a spec cannot exist without an identity field.
 */
public record EntitySpec(ElementName name, Field identity, List<Field> fields) {

    public EntitySpec {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(identity, "identity");
        fields = List.copyOf(fields == null ? List.of() : fields);
        FieldType idType = identity.type();
        if (!(idType instanceof FieldType.Builtin || idType instanceof FieldType.ValueObjectRef)) {
            throw new DomainException("The identity of " + name + " must be a built-in type or a value object");
        }
        Set<FieldName> seen = new HashSet<>();
        seen.add(identity.name());
        for (Field field : fields) {
            if (!seen.add(field.name())) {
                throw new DomainException("Duplicate field '" + field.name() + "' in entity " + name);
            }
        }
    }

    /** Identity first, then the other fields. */
    public List<Field> allFields() {
        List<Field> all = new ArrayList<>();
        all.add(identity);
        all.addAll(fields);
        return List.copyOf(all);
    }
}
