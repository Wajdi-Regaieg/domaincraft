package com.domaincraft.domain.model;

import com.domaincraft.domain.exception.DomainException;

import java.util.Objects;

/**
 * Type of a field. The four kinds of reference are what lets the validator check the DDD rules:
 * <ul>
 *   <li>{@link Builtin}: String, Integer, ...</li>
 *   <li>{@link ValueObjectRef}: a value object of the context</li>
 *   <li>{@link EntityRef}: a direct object reference to an entity</li>
 *   <li>{@link AggregateIdRef}: a reference to another aggregate <b>by identity</b></li>
 *   <li>{@link ListOf}: a collection of one of the above</li>
 * </ul>
 */
public sealed interface FieldType {

    record Builtin(BuiltinType type) implements FieldType {
        public Builtin {
            Objects.requireNonNull(type, "type");
        }
    }

    record ValueObjectRef(ElementName target) implements FieldType {
        public ValueObjectRef {
            Objects.requireNonNull(target, "target");
        }
    }

    record EntityRef(ElementName target) implements FieldType {
        public EntityRef {
            Objects.requireNonNull(target, "target");
        }
    }

    record AggregateIdRef(ElementName target) implements FieldType {
        public AggregateIdRef {
            Objects.requireNonNull(target, "target");
        }
    }

    record ListOf(FieldType inner) implements FieldType {
        public ListOf {
            Objects.requireNonNull(inner, "inner");
            if (inner instanceof ListOf) {
                throw new DomainException("Nested lists are not supported");
            }
        }
    }

    static FieldType builtin(BuiltinType type) {
        return new Builtin(type);
    }

    /** The element type for a list, the type itself otherwise. */
    default FieldType leaf() {
        return this instanceof ListOf list ? list.inner() : this;
    }

    default boolean isList() {
        return this instanceof ListOf;
    }
}
