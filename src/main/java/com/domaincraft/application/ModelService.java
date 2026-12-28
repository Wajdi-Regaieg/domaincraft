package com.domaincraft.application;

import com.domaincraft.domain.model.*;
import com.domaincraft.domain.repository.ContextModelRepository;
import com.domaincraft.domain.service.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.function.Function;

/** Use cases: load the aggregate, ask it to act, save it, publish its events. No business rule here. */
@Service
@Transactional
public class ModelService {
    private final ContextModelRepository repository;
    private final ModelValidator validator;
    private final JavaSkeletonGenerator generator;
    private final ApplicationEventPublisher publisher;

    public ModelService(ContextModelRepository repository, ModelValidator validator,
                        JavaSkeletonGenerator generator, ApplicationEventPublisher publisher) {
        this.repository = repository;
        this.validator = validator;
        this.generator = generator;
        this.publisher = publisher;
    }

    public ContextModel create(String name, String basePackage) {
        ContextModel model = ContextModel.create(new ContextName(name), new PackageName(basePackage));
        saveAndPublish(model);
        return model;
    }

    public ContextModel find(String id) {
        return repository.findById(ModelId.of(id)).orElseThrow(() -> new ModelNotFoundException(id));
    }

    public List<ContextModel> findAll() {
        return repository.findAll();
    }

    public void delete(String id) {
        repository.deleteById(find(id).id());
    }

    public <T> T execute(String id, Function<ContextModel, T> command) {
        ContextModel model = find(id);
        T result = command.apply(model);
        saveAndPublish(model);
        return result;
    }

    public ValidationReport validate(String id) {
        return execute(id, model -> model.validate(validator));
    }

    public List<GeneratedFile> generate(String id) {
        return execute(id, model -> model.generateCode(generator));
    }

    private void saveAndPublish(ContextModel model) {
        repository.save(model);
        model.pullEvents().forEach(publisher::publishEvent);
    }
}
