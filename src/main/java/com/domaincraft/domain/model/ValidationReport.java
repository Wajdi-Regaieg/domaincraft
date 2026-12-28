package com.domaincraft.domain.model;

import java.util.List;

/** Result of validating a model. Value object. */
public record ValidationReport(List<Violation> violations) {

    public ValidationReport {
        violations = List.copyOf(violations);
    }

    public List<Violation> errors() {
        return violations.stream().filter(v -> v.severity() == Severity.ERROR).toList();
    }

    public List<Violation> warnings() {
        return violations.stream().filter(v -> v.severity() == Severity.WARNING).toList();
    }

    public boolean hasErrors() {
        return !errors().isEmpty();
    }

    public int errorCount() {
        return errors().size();
    }

    public int warningCount() {
        return warnings().size();
    }

    public boolean has(Rule rule) {
        return violations.stream().anyMatch(v -> v.rule() == rule);
    }
}
