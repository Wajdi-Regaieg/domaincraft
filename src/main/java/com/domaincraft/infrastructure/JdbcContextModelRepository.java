package com.domaincraft.infrastructure;

import com.domaincraft.domain.model.*;
import com.domaincraft.domain.repository.ContextModelRepository;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** Adapter of the repository port: one row per aggregate, stored as a JSON document. */
@Repository
public class JdbcContextModelRepository implements ContextModelRepository {

    @JsonTypeInfo(use = JsonTypeInfo.Id.CLASS)
    private interface Typed {}

    private record Aggregate(EntitySpec root, List<EntitySpec> children, List<Invariant> invariants) {}

    private record Document(ModelId id, ContextName name, PackageName basePackage, ModelStatus status,
                            List<Aggregate> aggregates, List<ValueObjectSpec> valueObjects, List<EventSpec> events) {}

    private final JdbcTemplate jdbc;
    private final ObjectMapper json = new ObjectMapper()
            .setVisibility(PropertyAccessor.GETTER, Visibility.NONE)
            .setVisibility(PropertyAccessor.IS_GETTER, Visibility.NONE)
            .setVisibility(PropertyAccessor.FIELD, Visibility.ANY)
            .addMixIn(FieldType.class, Typed.class);

    public JdbcContextModelRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(ContextModel m) {
        Document doc = new Document(m.id(), m.name(), m.basePackage(), m.status(),
                m.aggregates().stream().map(a -> new Aggregate(a.root(), a.children(), a.invariants())).toList(),
                List.copyOf(m.valueObjects()), List.copyOf(m.events()));
        try {
            jdbc.update("MERGE INTO context_model (id, document) KEY (id) VALUES (?, ?)",
                    m.id().toString(), json.writeValueAsString(doc));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public Optional<ContextModel> findById(ModelId id) {
        return jdbc.queryForList("SELECT document FROM context_model WHERE id = ?", String.class, id.toString())
                .stream().map(this::read).findFirst();
    }

    @Override
    public List<ContextModel> findAll() {
        return jdbc.queryForList("SELECT document FROM context_model", String.class).stream().map(this::read).toList();
    }

    @Override
    public void deleteById(ModelId id) {
        jdbc.update("DELETE FROM context_model WHERE id = ?", id.toString());
    }

    private ContextModel read(String text) {
        try {
            Document d = json.readValue(text, Document.class);
            return ContextModel.rehydrate(d.id(), d.name(), d.basePackage(), d.status(),
                    d.aggregates().stream()
                            .map(a -> AggregateSpec.rehydrate(a.root(), a.children(), a.invariants())).toList(),
                    d.valueObjects(), d.events());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
