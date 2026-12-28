package com.domaincraft.domain.service;

import com.domaincraft.domain.model.AggregateSpec;
import com.domaincraft.domain.model.ContextModel;
import com.domaincraft.domain.model.ElementName;
import com.domaincraft.domain.model.EntitySpec;
import com.domaincraft.domain.model.EventSpec;
import com.domaincraft.domain.model.Field;
import com.domaincraft.domain.model.FieldType;
import com.domaincraft.domain.model.Rule;
import com.domaincraft.domain.model.ValidationReport;
import com.domaincraft.domain.model.ValueObjectSpec;
import com.domaincraft.domain.model.Violation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * DOMAIN SERVICE: checks a whole {@link ContextModel} against the tactical DDD rules.
 * It is stateless and belongs to no single object because the rules compare several elements
 * (an entity of one aggregate against another aggregate, an event against its emitter...).
 */
public class ModelValidator {

    static final int MAX_ENTITIES_PER_AGGREGATE = 4;

    private static final Pattern CAMEL_BOUNDARY = Pattern.compile("(?<=[a-z0-9])(?=[A-Z])");
    private static final Set<String> IRREGULAR_PAST = Set.of(
            "sent", "paid", "built", "held", "made", "won", "lost", "left", "begun", "taken", "given",
            "chosen", "done", "found", "kept", "sold", "told", "bought", "brought", "withdrawn", "written");

    private enum Kind { ENTITY, VALUE_OBJECT, EVENT }

    /** Who owns the field being checked. {@code aggregate} is only set for entities. */
    private record Holder(Kind kind, String label, ElementName aggregate) {
    }

    public ValidationReport validate(ContextModel model) {
        List<Violation> out = new ArrayList<>();
        Set<ElementName> usedValueObjects = new HashSet<>();

        if (model.aggregates().isEmpty()) {
            out.add(new Violation(Rule.EMPTY_MODEL, model.name().value(),
                    "The model has no aggregate: declare at least one."));
        }

        for (AggregateSpec aggregate : model.aggregates()) {
            checkAggregateShape(aggregate, out);
            for (EntitySpec entity : aggregate.entities()) {
                for (Field field : entity.allFields()) {
                    checkField(model, new Holder(Kind.ENTITY, entity.name() + "." + field.name(), aggregate.name()),
                            field, out, usedValueObjects);
                }
            }
        }

        for (ValueObjectSpec vo : model.valueObjects()) {
            for (Field field : vo.fields()) {
                checkField(model, new Holder(Kind.VALUE_OBJECT, vo.name() + "." + field.name(), null),
                        field, out, usedValueObjects);
            }
        }

        for (EventSpec event : model.events()) {
            checkEventName(event, out);
            for (Field field : event.fields()) {
                checkField(model, new Holder(Kind.EVENT, event.name() + "." + field.name(), null),
                        field, out, usedValueObjects);
            }
        }

        for (ValueObjectSpec vo : model.valueObjects()) {
            if (!usedValueObjects.contains(vo.name())) {
                out.add(new Violation(Rule.UNUSED_VALUE_OBJECT, vo.name().value(),
                        "Value object " + vo.name() + " is not used by any entity, value object or event."));
            }
        }
        return new ValidationReport(out);
    }

    private void checkAggregateShape(AggregateSpec aggregate, List<Violation> out) {
        if (aggregate.invariants().isEmpty()) {
            out.add(new Violation(Rule.AGGREGATE_WITHOUT_INVARIANT, aggregate.name().value(),
                    "Aggregate " + aggregate.name() + " protects no invariant: an aggregate exists to keep a rule "
                            + "true, so declare one (or make it a simple entity)."));
        }
        if (aggregate.entities().size() > MAX_ENTITIES_PER_AGGREGATE) {
            out.add(new Violation(Rule.AGGREGATE_TOO_LARGE, aggregate.name().value(),
                    "Aggregate " + aggregate.name() + " has " + aggregate.entities().size()
                            + " entities (more than " + MAX_ENTITIES_PER_AGGREGATE
                            + "): keep aggregates small, split it and reference by identity."));
        }
    }

    private void checkEventName(EventSpec event, List<Violation> out) {
        String[] words = CAMEL_BOUNDARY.split(event.name().value());
        String last = words[words.length - 1].toLowerCase();
        if (!last.endsWith("ed") && !IRREGULAR_PAST.contains(last)) {
            out.add(new Violation(Rule.EVENT_NAME_NOT_PAST_TENSE, event.name().value(),
                    "Event " + event.name() + " should be named in the past tense (something that already happened)."));
        }
    }

    private void checkField(ContextModel model, Holder holder, Field field, List<Violation> out,
                            Set<ElementName> usedValueObjects) {
        if (holder.kind() == Kind.VALUE_OBJECT && field.name().value().equalsIgnoreCase("id")) {
            out.add(new Violation(Rule.IDENTITY_FIELD_IN_VALUE_OBJECT, holder.label(),
                    holder.label() + " looks like an identity: value objects have none. Use an entity instead?"));
        }

        FieldType leaf = field.type().leaf();
        switch (leaf) {
            case FieldType.Builtin builtin -> {
                // always valid
            }
            case FieldType.ValueObjectRef ref -> {
                if (model.hasValueObject(ref.target())) {
                    usedValueObjects.add(ref.target());
                } else {
                    out.add(unknown(holder, ref.target()));
                }
            }
            case FieldType.EntityRef ref -> checkEntityReference(model, holder, ref, out);
            case FieldType.AggregateIdRef ref -> checkAggregateIdReference(model, holder, ref, out);
            case FieldType.ListOf list -> throw new IllegalStateException("leaf() never returns a list");
        }
    }

    private void checkEntityReference(ContextModel model, Holder holder, FieldType.EntityRef ref,
                                      List<Violation> out) {
        switch (holder.kind()) {
            case VALUE_OBJECT -> out.add(new Violation(Rule.VALUE_OBJECT_REFERENCES_ENTITY, holder.label(),
                    holder.label() + " references entity " + ref.target()
                            + ": a value object must not depend on an entity."));
            case EVENT -> out.add(new Violation(Rule.EVENT_REFERENCES_ENTITY, holder.label(),
                    holder.label() + " carries entity " + ref.target()
                            + ": an event is an immutable fact, carry identifiers or value objects instead."));
            case ENTITY -> {
                Optional<AggregateSpec> owner = model.findAggregateOwning(ref.target());
                if (owner.isEmpty()) {
                    out.add(unknown(holder, ref.target()));
                } else if (!owner.get().name().equals(holder.aggregate())) {
                    out.add(new Violation(Rule.CROSS_AGGREGATE_OBJECT_REFERENCE, holder.label(),
                            holder.label() + " holds a direct reference to " + ref.target() + ", which belongs to aggregate "
                                    + owner.get().name() + ". Reference another aggregate by identity (AggregateIdRef)."));
                }
            }
        }
    }

    private void checkAggregateIdReference(ContextModel model, Holder holder, FieldType.AggregateIdRef ref,
                                           List<Violation> out) {
        if (model.aggregate(ref.target()).isEmpty()) {
            if (model.findAggregateOwning(ref.target()).isPresent()) {
                out.add(new Violation(Rule.AGGREGATE_ID_REF_NOT_A_ROOT, holder.label(),
                        holder.label() + " references " + ref.target() + " by identity, but it is not an aggregate root: "
                                + "only roots can be referenced from outside their aggregate."));
            } else {
                out.add(unknown(holder, ref.target()));
            }
        } else if (holder.kind() == Kind.ENTITY && ref.target().equals(holder.aggregate())) {
            out.add(new Violation(Rule.SELF_AGGREGATE_ID_REFERENCE, holder.label(),
                    holder.label() + " references its own aggregate by identity: is that a tree structure on purpose?"));
        }
    }

    private Violation unknown(Holder holder, ElementName target) {
        return new Violation(Rule.UNKNOWN_REFERENCE, holder.label(),
                holder.label() + " refers to " + target + ", which does not exist in this model.");
    }
}
