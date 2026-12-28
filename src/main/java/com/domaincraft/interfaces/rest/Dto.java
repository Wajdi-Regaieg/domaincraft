package com.domaincraft.interfaces.rest;

import com.domaincraft.domain.model.*;

import java.util.List;

/** Request and response shapes. A type is written "STRING", "vo:Money", "id:Book", "entity:Line" or "list:vo:Money". */
final class Dto {
    record NewModel(String name, String basePackage) {}
    record FieldDto(String name, String type) {
        Field toDomain() { return new Field(new FieldName(name), parse(type)); }
    }
    record EntityDto(String name, FieldDto identity, List<FieldDto> fields) {
        EntitySpec toDomain() { return new EntitySpec(new ElementName(name), identity.toDomain(), Dto.fields(fields)); }
    }
    record InvariantDto(String description) {}
    record ValueObjectDto(String name, List<FieldDto> fields) {}
    record EventDto(String name, String emittedBy, List<FieldDto> fields) {}
    record ModelView(String id, String name, String basePackage, String status,
                     List<String> aggregates, List<String> valueObjects, List<String> events) {
        static ModelView of(ContextModel m) {
            return new ModelView(m.id().toString(), m.name().toString(), m.basePackage().toString(), m.status().name(),
                    m.aggregates().stream().map(a -> a.name().toString()).toList(),
                    m.valueObjects().stream().map(v -> v.name().toString()).toList(),
                    m.events().stream().map(e -> e.name().toString()).toList());
        }
    }

    static List<Field> fields(List<FieldDto> list) {
        return list == null ? List.of() : list.stream().map(FieldDto::toDomain).toList();
    }

    static FieldType parse(String text) {
        String[] p = text.split(":", 2);
        if (p.length == 1) return new FieldType.Builtin(BuiltinType.valueOf(text.toUpperCase()));
        return switch (p[0]) {
            case "vo" -> new FieldType.ValueObjectRef(new ElementName(p[1]));
            case "entity" -> new FieldType.EntityRef(new ElementName(p[1]));
            case "id" -> new FieldType.AggregateIdRef(new ElementName(p[1]));
            case "list" -> new FieldType.ListOf(parse(p[1]));
            default -> throw new IllegalArgumentException("Unknown type: " + text);
        };
    }
}
