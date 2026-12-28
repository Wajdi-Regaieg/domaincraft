package com.domaincraft.domain.model;

public enum Severity {
    /** Blocks validation: the model breaks a DDD rule. */
    ERROR,
    /** Does not block validation: a design smell worth a second look. */
    WARNING
}
