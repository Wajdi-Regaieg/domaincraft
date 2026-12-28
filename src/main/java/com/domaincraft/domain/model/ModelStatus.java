package com.domaincraft.domain.model;

/** Life cycle of a context model: DRAFT -> VALIDATED -> GENERATED. Any change sends it back to DRAFT. */
public enum ModelStatus {
    DRAFT,
    VALIDATED,
    GENERATED
}
