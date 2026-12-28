package com.domaincraft.domain.model;

import com.domaincraft.domain.SampleModels;
import com.domaincraft.domain.event.ContextModelEvent;
import com.domaincraft.domain.event.ContextModelEvent.CodeGenerated;
import com.domaincraft.domain.event.ContextModelEvent.ModelCreated;
import com.domaincraft.domain.event.ContextModelEvent.ModelRejected;
import com.domaincraft.domain.event.ContextModelEvent.ModelValidated;
import com.domaincraft.domain.exception.DomainException;
import com.domaincraft.domain.exception.ModelStateException;
import com.domaincraft.domain.service.GeneratedFile;
import com.domaincraft.domain.service.JavaSkeletonGenerator;
import com.domaincraft.domain.service.ModelValidator;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.domaincraft.domain.SampleModels.en;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests of the aggregate root: its invariants and its life cycle. */
class ContextModelTest {

    private final ModelValidator validator = new ModelValidator();
    private final JavaSkeletonGenerator generator = new JavaSkeletonGenerator();

    @Test
    void aNewModelIsADraftAndAnnouncesItsCreation() {
        ContextModel model = ContextModel.create(new ContextName("Library"), new PackageName("com.example"));

        assertEquals(ModelStatus.DRAFT, model.status());
        List<ContextModelEvent> events = model.pullEvents();
        assertEquals(1, events.size());
        assertTrue(events.get(0) instanceof ModelCreated);
    }

    @Test
    void pullingEventsForgetsThem() {
        ContextModel model = SampleModels.library();
        assertFalse(model.pullEvents().isEmpty());
        assertTrue(model.pullEvents().isEmpty());
    }

    @Test
    void aNameCanOnlyHaveOneMeaningInTheContext() {
        ContextModel model = SampleModels.library();

        DomainException error = assertThrows(DomainException.class, () -> model.addValueObject(
                new ValueObjectSpec(en("Book"), List.of(Field.of("value", BuiltinType.STRING)))));
        assertTrue(error.getMessage().contains("already used"));

        assertThrows(DomainException.class, () -> model.addEvent(new EventSpec(en("Isbn"), en("Book"), List.of())));
        assertThrows(DomainException.class, () -> model.addChildEntity(en("Book"),
                new EntitySpec(en("Loan"), Field.of("id2", BuiltinType.UUID), List.of())));
        assertThrows(DomainException.class, () -> model.addAggregate(
                new EntitySpec(en("BookCopy"), Field.of("copyId", BuiltinType.UUID), List.of())));
    }

    @Test
    void anEventMustBeEmittedByAnExistingAggregate() {
        ContextModel model = SampleModels.library();
        assertThrows(DomainException.class,
                () -> model.addEvent(new EventSpec(en("GhostHaunted"), en("Ghost"), List.of())));
    }

    @Test
    void aChildEntityNeedsAnExistingAggregate() {
        ContextModel model = SampleModels.library();
        assertThrows(DomainException.class, () -> model.addChildEntity(en("Ghost"),
                new EntitySpec(en("Spirit"), Field.of("spiritId", BuiltinType.UUID), List.of())));
    }

    @Test
    void aCleanModelBecomesValidated() {
        ContextModel model = SampleModels.library();
        model.pullEvents();

        ValidationReport report = model.validate(validator);

        assertFalse(report.hasErrors());
        assertEquals(ModelStatus.VALIDATED, model.status());
        assertTrue(model.pullEvents().stream().anyMatch(e -> e instanceof ModelValidated));
    }

    @Test
    void aModelWithErrorsStaysADraftAndIsRejected() {
        ContextModel model = SampleModels.library();
        model.addValueObject(new ValueObjectSpec(en("Broken"),
                List.of(Field.of("owner", new FieldType.EntityRef(en("Book"))))));
        model.pullEvents();

        ValidationReport report = model.validate(validator);

        assertTrue(report.hasErrors());
        assertEquals(ModelStatus.DRAFT, model.status());
        assertTrue(model.pullEvents().stream().anyMatch(e -> e instanceof ModelRejected));
    }

    @Test
    void anyChangeSendsAValidatedModelBackToDraft() {
        ContextModel model = SampleModels.library();
        model.validate(validator);
        assertEquals(ModelStatus.VALIDATED, model.status());

        model.addValueObject(new ValueObjectSpec(en("Shelf"), List.of(Field.of("label", BuiltinType.STRING))));

        assertEquals(ModelStatus.DRAFT, model.status());
    }

    @Test
    void codeCannotBeGeneratedFromADraft() {
        ContextModel model = SampleModels.library();
        assertThrows(ModelStateException.class, () -> model.generateCode(generator));
    }

    @Test
    void generatingCodeMarksTheModelAsGeneratedAndAnnouncesIt() {
        ContextModel model = SampleModels.library();
        model.validate(validator);
        model.pullEvents();

        List<GeneratedFile> files = model.generateCode(generator);

        assertFalse(files.isEmpty());
        assertEquals(ModelStatus.GENERATED, model.status());
        assertTrue(model.pullEvents().stream().anyMatch(e -> e instanceof CodeGenerated));
    }

    @Test
    void anAggregateThatStillEmitsEventsCannotBeRemoved() {
        ContextModel model = SampleModels.library();

        DomainException error = assertThrows(DomainException.class, () -> model.removeAggregate(en("Loan")));
        assertTrue(error.getMessage().contains("still emits"));

        model.removeEvent(en("BookBorrowed"));
        model.removeEvent(en("BookReturned"));
        model.removeAggregate(en("Loan"));
        assertTrue(model.aggregate(en("Loan")).isEmpty());
    }

    @Test
    void theInsideOfTheAggregateCannotBeModifiedFromOutside() {
        ContextModel model = SampleModels.library();

        assertThrows(UnsupportedOperationException.class, () -> model.aggregates().clear());
        AggregateSpec book = model.aggregate(en("Book")).orElseThrow();
        assertThrows(UnsupportedOperationException.class, () -> book.children().clear());
        assertThrows(UnsupportedOperationException.class, () -> book.invariants().clear());
    }
}
