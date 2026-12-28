package com.domaincraft.domain.repository;

import com.domaincraft.domain.model.ContextModel;
import com.domaincraft.domain.model.ModelId;

import java.util.List;
import java.util.Optional;

/** Port: the illusion of an in-memory collection of context models. Implemented in the infrastructure layer. */
public interface ContextModelRepository {

    void save(ContextModel model);

    Optional<ContextModel> findById(ModelId id);

    List<ContextModel> findAll();

    void deleteById(ModelId id);
}
