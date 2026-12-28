package com.domaincraft.domain.model;

/** One problem found in a model. */
public record Violation(Rule rule, String element, String message) {

    public Severity severity() {
        return rule.severity();
    }
}
