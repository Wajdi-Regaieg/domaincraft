package com.domaincraft.domain.model;

import com.domaincraft.domain.event.ContextModelEvent;
import com.domaincraft.domain.event.ContextModelEvent.CodeGenerated;
import com.domaincraft.domain.event.ContextModelEvent.ElementAdded;
import com.domaincraft.domain.event.ContextModelEvent.ElementRemoved;
import com.domaincraft.domain.event.ContextModelEvent.ModelCreated;
import com.domaincraft.domain.event.ContextModelEvent.ModelRejected;
import com.domaincraft.domain.event.ContextModelEvent.ModelValidated;
import com.domaincraft.domain.exception.DomainException;
import com.domaincraft.domain.exception.ModelStateException;
import com.domaincraft.domain.service.GeneratedFile;
import com.domaincraft.domain.service.JavaSkeletonGenerator;
import com.domaincraft.domain.service.ModelValidator;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * AGGREGATE ROOT of the "Tactical Modeling" bounded context.
 *
 * <p>A context model describes the tactical design (aggregates, entities, value objects, domain events)
 * of one bounded context. The whole model is one consistency boundary because of two invariants that span
 * all its elements:
 * <ol>
 *   <li>a name is used by at most one element (one meaning per term of the ubiquitous language);</li>
 *   <li>a model can only be generated when it is VALIDATED, and any change makes it a DRAFT again.</li>
 * </ol>
 * Everything outside refers to the model through its {@link ModelId} and goes through this class to change it.
 */
public final class ContextModel {

    private final ModelId id;
    private ContextName name;
    private PackageName basePackage;
    private ModelStatus status;
    private final Map<ElementName, AggregateSpec> aggregates = new LinkedHashMap<>();
    private final Map<ElementName, ValueObjectSpec> valueObjects = new LinkedHashMap<>();
    private final Map<ElementName, EventSpec> events = new LinkedHashMap<>();
    private final List<ContextModelEvent> pendingEvents = new ArrayList<>();

    private ContextModel(ModelId id, ContextName name, PackageName basePackage, ModelStatus status) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.basePackage = Objects.requireNonNull(basePackage, "basePackage");
        this.status = Objects.requireNonNull(status, "status");
    }

    /** Factory: starts a new empty model in DRAFT status. */
    public static ContextModel create(ContextName name, PackageName basePackage) {
        ContextModel model = new ContextModel(ModelId.newId(), name, basePackage, ModelStatus.DRAFT);
        model.pendingEvents.add(new ModelCreated(model.id, Instant.now()));
        return model;
    }

    /** Rebuilds a model from storage. No event is emitted and no rule is re-checked. */
    public static ContextModel rehydrate(ModelId id, ContextName name, PackageName basePackage, ModelStatus status,
                                         Collection<AggregateSpec> aggregates,
                                         Collection<ValueObjectSpec> valueObjects,
                                         Collection<EventSpec> events) {
        ContextModel model = new ContextModel(id, name, basePackage, status);
        aggregates.forEach(a -> model.aggregates.put(a.name(), a));
        valueObjects.forEach(v -> model.valueObjects.put(v.name(), v));
        events.forEach(e -> model.events.put(e.name(), e));
        return model;
    }

    // ---------------------------------------------------------------- commands

    public void rename(ContextName newName) {
        this.name = Objects.requireNonNull(newName, "newName");
        status = ModelStatus.DRAFT;
    }

    public void changeBasePackage(PackageName newPackage) {
        this.basePackage = Objects.requireNonNull(newPackage, "newPackage");
        status = ModelStatus.DRAFT;
    }

    public void addAggregate(EntitySpec root) {
        requireFreeName(root.name());
        aggregates.put(root.name(), new AggregateSpec(root));
        changed(new ElementAdded(id, ElementKind.AGGREGATE, root.name().value(), Instant.now()));
    }

    public void addChildEntity(ElementName aggregate, EntitySpec child) {
        AggregateSpec spec = aggregateOrThrow(aggregate);
        requireFreeName(child.name());
        spec.addChild(child);
        changed(new ElementAdded(id, ElementKind.ENTITY, child.name().value(), Instant.now()));
    }

    public void declareInvariant(ElementName aggregate, Invariant invariant) {
        AggregateSpec spec = aggregateOrThrow(aggregate);
        spec.declare(invariant);
        changed(new ElementAdded(id, ElementKind.INVARIANT, aggregate + ": " + invariant.description(), Instant.now()));
    }

    public void addValueObject(ValueObjectSpec valueObject) {
        requireFreeName(valueObject.name());
        valueObjects.put(valueObject.name(), valueObject);
        changed(new ElementAdded(id, ElementKind.VALUE_OBJECT, valueObject.name().value(), Instant.now()));
    }

    public void addEvent(EventSpec event) {
        requireFreeName(event.name());
        aggregateOrThrow(event.emittedBy());
        events.put(event.name(), event);
        changed(new ElementAdded(id, ElementKind.DOMAIN_EVENT, event.name().value(), Instant.now()));
    }

    public void removeValueObject(ElementName valueObject) {
        if (valueObjects.remove(valueObject) == null) {
            throw new DomainException("No value object named " + valueObject);
        }
        changed(new ElementRemoved(id, ElementKind.VALUE_OBJECT, valueObject.value(), Instant.now()));
    }

    public void removeEvent(ElementName event) {
        if (events.remove(event) == null) {
            throw new DomainException("No domain event named " + event);
        }
        changed(new ElementRemoved(id, ElementKind.DOMAIN_EVENT, event.value(), Instant.now()));
    }

    public void removeAggregate(ElementName aggregate) {
        aggregateOrThrow(aggregate);
        events.values().stream()
                .filter(e -> e.emittedBy().equals(aggregate))
                .findFirst()
                .ifPresent(e -> {
                    throw new DomainException("Aggregate " + aggregate + " still emits event " + e.name()
                            + ": remove the event first");
                });
        aggregates.remove(aggregate);
        changed(new ElementRemoved(id, ElementKind.AGGREGATE, aggregate.value(), Instant.now()));
    }

    /**
     * Checks the model with the validator (a domain service, passed in: double dispatch).
     * A model without error becomes VALIDATED; otherwise it stays DRAFT.
     */
    public ValidationReport validate(ModelValidator validator) {
        ValidationReport report = validator.validate(this);
        if (report.hasErrors()) {
            status = ModelStatus.DRAFT;
            pendingEvents.add(new ModelRejected(id, report.errorCount(), Instant.now()));
        } else {
            status = ModelStatus.VALIDATED;
            pendingEvents.add(new ModelValidated(id, report.warningCount(), Instant.now()));
        }
        return report;
    }

    /** Invariant: only a validated model can be turned into code. */
    public List<GeneratedFile> generateCode(JavaSkeletonGenerator generator) {
        if (status == ModelStatus.DRAFT) {
            throw new ModelStateException("The model must be VALIDATED before generating code (current status: "
                    + status + ")");
        }
        List<GeneratedFile> files = generator.generate(this);
        status = ModelStatus.GENERATED;
        pendingEvents.add(new CodeGenerated(id, files.size(), Instant.now()));
        return files;
    }

    // ---------------------------------------------------------------- queries

    public ModelId id() {
        return id;
    }

    public ContextName name() {
        return name;
    }

    public PackageName basePackage() {
        return basePackage;
    }

    public ModelStatus status() {
        return status;
    }

    public Collection<AggregateSpec> aggregates() {
        return Collections.unmodifiableCollection(aggregates.values());
    }

    public Collection<ValueObjectSpec> valueObjects() {
        return Collections.unmodifiableCollection(valueObjects.values());
    }

    public Collection<EventSpec> events() {
        return Collections.unmodifiableCollection(events.values());
    }

    public Optional<AggregateSpec> aggregate(ElementName name) {
        return Optional.ofNullable(aggregates.get(name));
    }

    public boolean hasValueObject(ElementName name) {
        return valueObjects.containsKey(name);
    }

    /** The aggregate that owns an entity (root or child) with this name, if any. */
    public Optional<AggregateSpec> findAggregateOwning(ElementName entityName) {
        return aggregates.values().stream().filter(a -> a.ownsEntity(entityName)).findFirst();
    }

    /** Returns the events recorded since the last call, and forgets them. */
    public List<ContextModelEvent> pullEvents() {
        List<ContextModelEvent> copy = List.copyOf(pendingEvents);
        pendingEvents.clear();
        return copy;
    }

    // ---------------------------------------------------------------- internals

    private void changed(ContextModelEvent event) {
        status = ModelStatus.DRAFT;
        pendingEvents.add(event);
    }

    private AggregateSpec aggregateOrThrow(ElementName name) {
        AggregateSpec spec = aggregates.get(name);
        if (spec == null) {
            throw new DomainException("No aggregate named " + name + " in this model");
        }
        return spec;
    }

    private void requireFreeName(ElementName candidate) {
        boolean taken = valueObjects.containsKey(candidate)
                || events.containsKey(candidate)
                || aggregates.values().stream().anyMatch(a -> a.ownsEntity(candidate));
        if (taken) {
            throw new DomainException("The name " + candidate + " is already used in this context: "
                    + "the ubiquitous language needs one meaning per term");
        }
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof ContextModel that && id.equals(that.id));
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
