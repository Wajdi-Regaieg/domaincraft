package com.domaincraft.domain.service;

import com.domaincraft.domain.exception.DomainException;
import com.domaincraft.domain.model.AggregateSpec;
import com.domaincraft.domain.model.ContextModel;
import com.domaincraft.domain.model.ElementName;
import com.domaincraft.domain.model.EntitySpec;
import com.domaincraft.domain.model.EventSpec;
import com.domaincraft.domain.model.Field;
import com.domaincraft.domain.model.FieldType;
import com.domaincraft.domain.model.Invariant;
import com.domaincraft.domain.model.ValueObjectSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * DOMAIN SERVICE: turns a validated {@link ContextModel} into a Java skeleton.
 * Pure function (no I/O): one class per entity, one record per value object and event,
 * one repository interface per aggregate root (repositories exist for roots only).
 *
 * <pre>
 * {base}.{aggregate}      entities + repository of each aggregate
 * {base}.valueobjects     value objects (records)
 * {base}.domainevents     DomainEvent marker + event records
 * </pre>
 */
public class JavaSkeletonGenerator {

    public List<GeneratedFile> generate(ContextModel model) {
        String base = model.basePackage().value();
        List<GeneratedFile> files = new ArrayList<>();

        if (!model.events().isEmpty()) {
            files.add(file(eventPackage(base), "DomainEvent",
                    "package " + eventPackage(base) + ";\n\n"
                            + "/** Marker interface for the domain events of this context. */\n"
                            + "public interface DomainEvent {\n}\n"));
        }
        for (ValueObjectSpec vo : model.valueObjects()) {
            files.add(valueObject(model, vo));
        }
        for (AggregateSpec aggregate : model.aggregates()) {
            for (EntitySpec entity : aggregate.entities()) {
                files.add(entity(model, aggregate, entity));
            }
            files.add(repository(model, aggregate));
        }
        for (EventSpec event : model.events()) {
            files.add(event(model, event));
        }
        return List.copyOf(files);
    }

    // ------------------------------------------------------------ value objects and events

    private GeneratedFile valueObject(ContextModel model, ValueObjectSpec vo) {
        String pkg = valueObjectPackage(model.basePackage().value());
        Set<String> imports = new TreeSet<>();
        imports.add("java.util.Objects");
        vo.fields().forEach(f -> collectImports(model, f.type(), imports));

        StringBuilder sb = header(pkg, imports);
        sb.append("/** Value object ").append(vo.name()).append(": immutable, compared by its attributes. */\n");
        sb.append("public record ").append(vo.name()).append("(").append(components(model, vo.fields())).append(") {\n");
        sb.append("    public ").append(vo.name()).append(" {\n");
        appendNullChecks(sb, vo.fields());
        sb.append("    }\n}\n");
        return file(pkg, vo.name().value(), sb.toString());
    }

    private GeneratedFile event(ContextModel model, EventSpec event) {
        String pkg = eventPackage(model.basePackage().value());
        Set<String> imports = new TreeSet<>();
        imports.add("java.util.Objects");
        event.fields().forEach(f -> collectImports(model, f.type(), imports));
        addValueObjectImport(model, pkg, imports);

        StringBuilder sb = header(pkg, imports);
        sb.append("/** Domain event emitted by aggregate ").append(event.emittedBy()).append(". */\n");
        sb.append("public record ").append(event.name()).append("(").append(components(model, event.fields()))
                .append(") implements DomainEvent {\n");
        if (!event.fields().isEmpty()) {
            sb.append("    public ").append(event.name()).append(" {\n");
            appendNullChecks(sb, event.fields());
            sb.append("    }\n");
        }
        sb.append("}\n");
        return file(pkg, event.name().value(), sb.toString());
    }

    // ------------------------------------------------------------ entities and repositories

    private GeneratedFile entity(ContextModel model, AggregateSpec aggregate, EntitySpec entity) {
        boolean root = entity.name().equals(aggregate.name());
        String pkg = aggregatePackage(model.basePackage().value(), aggregate.name());
        Set<String> imports = new TreeSet<>();
        imports.add("java.util.Objects");
        entity.allFields().forEach(f -> collectImports(model, f.type(), imports));
        addValueObjectImport(model, pkg, imports);

        StringBuilder sb = header(pkg, imports);
        sb.append("/**\n * ").append(root ? "Aggregate root " : "Entity ").append(entity.name());
        if (!root) {
            sb.append(" (part of aggregate ").append(aggregate.name()).append(")");
        }
        sb.append(".\n");
        if (root && !aggregate.invariants().isEmpty()) {
            sb.append(" *\n * <p>Invariants to enforce in the business methods:\n * <ul>\n");
            for (Invariant invariant : aggregate.invariants()) {
                sb.append(" *   <li>").append(docText(invariant.description())).append("</li>\n");
            }
            sb.append(" * </ul>\n");
        }
        sb.append(" */\n");
        sb.append("public class ").append(entity.name()).append(" {\n\n");

        Field id = entity.identity();
        sb.append("    private final ").append(javaType(model, id.type())).append(' ').append(id.name()).append(";\n");
        for (Field field : entity.fields()) {
            sb.append("    private ").append(javaType(model, field.type())).append(' ').append(field.name()).append(";\n");
        }

        sb.append("\n    public ").append(entity.name()).append("(").append(components(model, entity.allFields()))
                .append(") {\n");
        for (Field field : entity.allFields()) {
            sb.append("        this.").append(field.name()).append(" = ").append(assignment(field)).append(";\n");
        }
        sb.append("    }\n\n");

        for (Field field : entity.allFields()) {
            sb.append("    public ").append(javaType(model, field.type())).append(" get")
                    .append(capitalize(field.name().value())).append("() {\n")
                    .append("        return ").append(field.name()).append(";\n    }\n\n");
        }

        String idName = id.name().value();
        sb.append("    @Override\n    public boolean equals(Object other) {\n")
                .append("        return this == other || (other instanceof ").append(entity.name())
                .append(" that && ").append(idName).append(".equals(that.").append(idName).append("));\n    }\n\n")
                .append("    @Override\n    public int hashCode() {\n        return ").append(idName)
                .append(".hashCode();\n    }\n}\n");
        return file(pkg, entity.name().value(), sb.toString());
    }

    private GeneratedFile repository(ContextModel model, AggregateSpec aggregate) {
        String pkg = aggregatePackage(model.basePackage().value(), aggregate.name());
        Set<String> imports = new TreeSet<>();
        imports.add("java.util.Optional");
        collectImports(model, aggregate.root().identity().type(), imports);
        addValueObjectImport(model, pkg, imports);

        String idType = javaType(model, aggregate.root().identity().type());
        StringBuilder sb = header(pkg, imports);
        sb.append("/** Repository of aggregate ").append(aggregate.name()).append(": only roots have one. */\n");
        sb.append("public interface ").append(aggregate.name()).append("Repository {\n\n");
        sb.append("    Optional<").append(aggregate.name()).append("> findById(").append(idType).append(" id);\n\n");
        sb.append("    void save(").append(aggregate.name()).append(" aggregate);\n}\n");
        return file(pkg, aggregate.name().value() + "Repository", sb.toString());
    }

    // ------------------------------------------------------------ helpers

    private static StringBuilder header(String pkg, Set<String> imports) {
        StringBuilder sb = new StringBuilder("package ").append(pkg).append(";\n\n");
        for (String imported : imports) {
            sb.append("import ").append(imported).append(";\n");
        }
        if (!imports.isEmpty()) {
            sb.append('\n');
        }
        return sb;
    }

    private static void addValueObjectImport(ContextModel model, String currentPackage, Set<String> imports) {
        String voPackage = valueObjectPackage(model.basePackage().value());
        if (!model.valueObjects().isEmpty() && !voPackage.equals(currentPackage)) {
            imports.add(voPackage + ".*");
        }
    }

    private static void appendNullChecks(StringBuilder sb, List<Field> fields) {
        for (Field field : fields) {
            sb.append("        ").append(field.name()).append(" = ").append(assignment(field)).append(";\n");
        }
    }

    private static String assignment(Field field) {
        String check = "Objects.requireNonNull(" + field.name() + ", \"" + field.name() + "\")";
        return field.type().isList() ? "List.copyOf(" + check + ")" : check;
    }

    private static String components(ContextModel model, List<Field> fields) {
        return fields.stream()
                .map(f -> javaType(model, f.type()) + " " + f.name())
                .collect(Collectors.joining(", "));
    }

    private static String javaType(ContextModel model, FieldType type) {
        return switch (type) {
            case FieldType.Builtin b -> b.type().javaType();
            case FieldType.ValueObjectRef r -> r.target().value();
            case FieldType.EntityRef r -> r.target().value();
            case FieldType.AggregateIdRef r -> javaType(model, identityOf(model, r.target()));
            case FieldType.ListOf l -> "List<" + javaType(model, l.inner()) + ">";
        };
    }

    private static void collectImports(ContextModel model, FieldType type, Set<String> imports) {
        switch (type) {
            case FieldType.Builtin b -> b.type().importName().ifPresent(imports::add);
            case FieldType.ListOf l -> {
                imports.add("java.util.List");
                collectImports(model, l.inner(), imports);
            }
            case FieldType.AggregateIdRef r -> collectImports(model, identityOf(model, r.target()), imports);
            case FieldType.ValueObjectRef r -> {
                // same package or covered by the value objects wildcard import
            }
            case FieldType.EntityRef r -> {
                // same package (validated models only reference entities of their own aggregate)
            }
        }
    }

    private static FieldType identityOf(ContextModel model, ElementName aggregate) {
        return model.aggregate(aggregate)
                .orElseThrow(() -> new DomainException("Unknown aggregate " + aggregate))
                .root().identity().type();
    }

    private static String docText(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("*/", "* /").replace("\n", " ");
    }

    private static String capitalize(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private static String aggregatePackage(String base, ElementName aggregate) {
        return base + "." + aggregate.value().toLowerCase(Locale.ROOT);
    }

    private static String valueObjectPackage(String base) {
        return base + ".valueobjects";
    }

    private static String eventPackage(String base) {
        return base + ".domainevents";
    }

    private static GeneratedFile file(String pkg, String className, String content) {
        return new GeneratedFile("src/main/java/" + pkg.replace('.', '/') + "/" + className + ".java", content);
    }
}
