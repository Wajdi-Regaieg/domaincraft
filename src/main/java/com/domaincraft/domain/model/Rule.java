package com.domaincraft.domain.model;

import static com.domaincraft.domain.model.Severity.ERROR;
import static com.domaincraft.domain.model.Severity.WARNING;

/** The DDD rules checked by the model validator. */
public enum Rule {
    EMPTY_MODEL(ERROR),
    UNKNOWN_REFERENCE(ERROR),
    CROSS_AGGREGATE_OBJECT_REFERENCE(ERROR),
    AGGREGATE_ID_REF_NOT_A_ROOT(ERROR),
    VALUE_OBJECT_REFERENCES_ENTITY(ERROR),
    EVENT_REFERENCES_ENTITY(ERROR),
    AGGREGATE_WITHOUT_INVARIANT(WARNING),
    AGGREGATE_TOO_LARGE(WARNING),
    EVENT_NAME_NOT_PAST_TENSE(WARNING),
    IDENTITY_FIELD_IN_VALUE_OBJECT(WARNING),
    UNUSED_VALUE_OBJECT(WARNING),
    SELF_AGGREGATE_ID_REFERENCE(WARNING);

    private final Severity severity;

    Rule(Severity severity) {
        this.severity = severity;
    }

    public Severity severity() {
        return severity;
    }
}
