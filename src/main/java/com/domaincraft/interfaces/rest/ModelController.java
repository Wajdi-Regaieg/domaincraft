package com.domaincraft.interfaces.rest;

import com.domaincraft.application.ModelService;
import com.domaincraft.domain.model.*;
import com.domaincraft.domain.service.GeneratedFile;
import com.domaincraft.interfaces.rest.Dto.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.function.Consumer;

@RestController
@RequestMapping("/api/models")
class ModelController {
    private final ModelService service;

    ModelController(ModelService service) { this.service = service; }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    ModelView create(@RequestBody NewModel body) { return ModelView.of(service.create(body.name(), body.basePackage())); }

    @GetMapping
    List<ModelView> all() { return service.findAll().stream().map(ModelView::of).toList(); }

    @GetMapping("/{id}")
    ModelView one(@PathVariable String id) { return ModelView.of(service.find(id)); }

    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String id) { service.delete(id); }

    @PostMapping("/{id}/aggregates")
    ModelView addAggregate(@PathVariable String id, @RequestBody EntityDto root) {
        return change(id, m -> m.addAggregate(root.toDomain()));
    }

    @PostMapping("/{id}/aggregates/{aggregate}/entities")
    ModelView addEntity(@PathVariable String id, @PathVariable String aggregate, @RequestBody EntityDto child) {
        return change(id, m -> m.addChildEntity(new ElementName(aggregate), child.toDomain()));
    }

    @PostMapping("/{id}/aggregates/{aggregate}/invariants")
    ModelView addInvariant(@PathVariable String id, @PathVariable String aggregate, @RequestBody InvariantDto body) {
        return change(id, m -> m.declareInvariant(new ElementName(aggregate), new Invariant(body.description())));
    }

    @PostMapping("/{id}/value-objects")
    ModelView addValueObject(@PathVariable String id, @RequestBody ValueObjectDto body) {
        return change(id, m -> m.addValueObject(
                new ValueObjectSpec(new ElementName(body.name()), Dto.fields(body.fields()))));
    }

    @PostMapping("/{id}/events")
    ModelView addEvent(@PathVariable String id, @RequestBody EventDto body) {
        return change(id, m -> m.addEvent(new EventSpec(new ElementName(body.name()),
                new ElementName(body.emittedBy()), Dto.fields(body.fields()))));
    }

    @PostMapping("/{id}/validate")
    ValidationReport validate(@PathVariable String id) { return service.validate(id); }

    @PostMapping("/{id}/generate")
    List<GeneratedFile> generate(@PathVariable String id) { return service.generate(id); }

    private ModelView change(String id, Consumer<ContextModel> command) {
        return service.execute(id, m -> { command.accept(m); return ModelView.of(m); });
    }
}
