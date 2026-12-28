package com.domaincraft.domain.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Entity of the {@link ContextModel} aggregate. Its identity is the name of its root entity.
 * It can only be modified through the aggregate root: mutators are package-private.
 */
public final class AggregateSpec {

    private final EntitySpec root;
    private final List<EntitySpec> children = new ArrayList<>();
    private final List<Invariant> invariants = new ArrayList<>();

    AggregateSpec(EntitySpec root) {
        this.root = Objects.requireNonNull(root, "root");
    }

    /** Rebuilds an aggregate spec from storage (no business checks: the data was valid when saved). */
    public static AggregateSpec rehydrate(EntitySpec root, List<EntitySpec> children, List<Invariant> invariants) {
        AggregateSpec spec = new AggregateSpec(root);
        spec.children.addAll(children);
        spec.invariants.addAll(invariants);
        return spec;
    }

    public ElementName name() {
        return root.name();
    }

    public EntitySpec root() {
        return root;
    }

    public List<EntitySpec> children() {
        return Collections.unmodifiableList(children);
    }

    public List<Invariant> invariants() {
        return Collections.unmodifiableList(invariants);
    }

    /** The root followed by the child entities. */
    public List<EntitySpec> entities() {
        List<EntitySpec> all = new ArrayList<>();
        all.add(root);
        all.addAll(children);
        return List.copyOf(all);
    }

    public boolean ownsEntity(ElementName entityName) {
        return root.name().equals(entityName) || children.stream().anyMatch(c -> c.name().equals(entityName));
    }

    void addChild(EntitySpec child) {
        children.add(child);
    }

    void declare(Invariant invariant) {
        if (!invariants.contains(invariant)) {
            invariants.add(invariant);
        }
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof AggregateSpec that && name().equals(that.name()));
    }

    @Override
    public int hashCode() {
        return name().hashCode();
    }
}
