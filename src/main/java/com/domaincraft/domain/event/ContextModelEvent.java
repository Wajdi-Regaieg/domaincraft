package com.domaincraft.domain.event;

import com.domaincraft.domain.model.ElementKind;
import com.domaincraft.domain.model.ModelId;

import java.time.Instant;

/**
 * Domain events emitted by the {@code ContextModel} aggregate: facts that already happened,
 * named in the past tense. They are collected by the aggregate and published by the application layer.
 */
public sealed interface ContextModelEvent {

    ModelId modelId();

    Instant occurredOn();

    record ModelCreated(ModelId modelId, Instant occurredOn) implements ContextModelEvent {
    }

    record ElementAdded(ModelId modelId, ElementKind kind, String name, Instant occurredOn)
            implements ContextModelEvent {
    }

    record ElementRemoved(ModelId modelId, ElementKind kind, String name, Instant occurredOn)
            implements ContextModelEvent {
    }

    record ModelValidated(ModelId modelId, int warnings, Instant occurredOn) implements ContextModelEvent {
    }

    record ModelRejected(ModelId modelId, int errors, Instant occurredOn) implements ContextModelEvent {
    }

    record CodeGenerated(ModelId modelId, int fileCount, Instant occurredOn) implements ContextModelEvent {
    }
}
