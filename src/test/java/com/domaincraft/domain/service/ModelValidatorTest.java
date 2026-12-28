package com.domaincraft.domain.service;

import com.domaincraft.domain.SampleModels;
import com.domaincraft.domain.model.BuiltinType;
import com.domaincraft.domain.model.ContextModel;
import com.domaincraft.domain.model.ContextName;
import com.domaincraft.domain.model.EntitySpec;
import com.domaincraft.domain.model.EventSpec;
import com.domaincraft.domain.model.Field;
import com.domaincraft.domain.model.FieldType.AggregateIdRef;
import com.domaincraft.domain.model.FieldType.EntityRef;
import com.domaincraft.domain.model.FieldType.ValueObjectRef;
import com.domaincraft.domain.model.Invariant;
import com.domaincraft.domain.model.ModelStatus;
import com.domaincraft.domain.model.PackageName;
import com.domaincraft.domain.model.Rule;
import com.domaincraft.domain.model.ValidationReport;
import com.domaincraft.domain.model.ValueObjectSpec;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.domaincraft.domain.SampleModels.en;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** One test per DDD rule checked by the domain service. */
class ModelValidatorTest {

    private final ModelValidator validator = new ModelValidator();

    /** The library model plus a "Shelf" aggregate that has one extra field (the thing under test). */
    private static ContextModel libraryWithShelf(Field extra) {
        ContextModel model = SampleModels.library();
        model.addAggregate(new EntitySpec(en("Shelf"), Field.of("shelfId", BuiltinType.UUID), List.of(extra)));
        model.declareInvariant(en("Shelf"), new Invariant("A shelf holds at most one hundred books"));
        return model;
    }

    @Test
    void theSampleModelIsClean() {
        ValidationReport report = validator.validate(SampleModels.library());
        assertTrue(report.violations().isEmpty(), report.violations().toString());
    }

    @Test
    void anEmptyModelIsAnError() {
        ContextModel empty = ContextModel.create(new ContextName("Empty"), new PackageName("com.test"));
        assertTrue(validator.validate(empty).has(Rule.EMPTY_MODEL));
    }

    @Test
    void aDirectReferenceToAnotherAggregateIsAnError() {
        ValidationReport toRoot = validator.validate(
                libraryWithShelf(Field.of("book", new EntityRef(en("Book")))));
        ValidationReport toChild = validator.validate(
                libraryWithShelf(Field.of("copy", new EntityRef(en("BookCopy")))));

        assertTrue(toRoot.has(Rule.CROSS_AGGREGATE_OBJECT_REFERENCE));
        assertTrue(toChild.has(Rule.CROSS_AGGREGATE_OBJECT_REFERENCE));
    }

    @Test
    void aReferenceByIdentityToAnotherAggregateRootIsAccepted() {
        ValidationReport report = validator.validate(
                libraryWithShelf(Field.of("book", new AggregateIdRef(en("Book")))));
        assertTrue(report.violations().isEmpty(), report.violations().toString());
    }

    @Test
    void aReferenceByIdentityToANonRootIsAnError() {
        ValidationReport report = validator.validate(
                libraryWithShelf(Field.of("copy", new AggregateIdRef(en("BookCopy")))));
        assertTrue(report.has(Rule.AGGREGATE_ID_REF_NOT_A_ROOT));
    }

    @Test
    void referencesToNothingAreErrors() {
        assertTrue(validator.validate(libraryWithShelf(Field.of("a", new ValueObjectRef(en("Ghost")))))
                .has(Rule.UNKNOWN_REFERENCE));
        assertTrue(validator.validate(libraryWithShelf(Field.of("b", new EntityRef(en("Ghost")))))
                .has(Rule.UNKNOWN_REFERENCE));
        assertTrue(validator.validate(libraryWithShelf(Field.of("c", new AggregateIdRef(en("Ghost")))))
                .has(Rule.UNKNOWN_REFERENCE));
    }

    @Test
    void aValueObjectMustNotReferenceAnEntity() {
        ContextModel model = SampleModels.library();
        model.addValueObject(new ValueObjectSpec(en("Wrapper"), List.of(Field.of("book", new EntityRef(en("Book"))))));

        assertTrue(validator.validate(model).has(Rule.VALUE_OBJECT_REFERENCES_ENTITY));
    }

    @Test
    void anEventMustNotCarryAnEntity() {
        ContextModel model = SampleModels.library();
        model.addEvent(new EventSpec(en("ShelfStocked"), en("Book"), List.of(Field.of("book", new EntityRef(en("Book"))))));

        assertTrue(validator.validate(model).has(Rule.EVENT_REFERENCES_ENTITY));
    }

    @Test
    void anAggregateWithoutInvariantIsOnlyAWarning() {
        ContextModel model = SampleModels.library();
        model.addAggregate(new EntitySpec(en("Author"), Field.of("authorId", BuiltinType.UUID),
                List.of(Field.of("name", BuiltinType.STRING))));

        ValidationReport report = validator.validate(model);
        assertTrue(report.has(Rule.AGGREGATE_WITHOUT_INVARIANT));
        assertFalse(report.hasErrors());

        model.validate(validator);
        assertEquals(ModelStatus.VALIDATED, model.status());
    }

    @Test
    void aTooLargeAggregateIsAWarning() {
        ContextModel model = SampleModels.library();
        for (String child : List.of("PartA", "PartB", "PartC", "PartD")) {
            model.addChildEntity(en("Member"),
                    new EntitySpec(en(child), Field.of(child.toLowerCase() + "Id", BuiltinType.UUID), List.of()));
        }
        assertTrue(validator.validate(model).has(Rule.AGGREGATE_TOO_LARGE));
    }

    @Test
    void eventNamesShouldBeInThePastTense() {
        ContextModel model = SampleModels.library();
        model.addEvent(new EventSpec(en("BorrowBook"), en("Loan"), List.of()));
        model.addEvent(new EventSpec(en("FineSent"), en("Loan"), List.of()));
        model.addEvent(new EventSpec(en("FinePaid"), en("Loan"), List.of()));

        ValidationReport report = validator.validate(model);
        List<String> flagged = report.violations().stream()
                .filter(v -> v.rule() == Rule.EVENT_NAME_NOT_PAST_TENSE).map(v -> v.element()).toList();
        assertEquals(List.of("BorrowBook"), flagged);
    }

    @Test
    void anUnusedValueObjectIsAWarning() {
        ContextModel model = SampleModels.library();
        model.addValueObject(new ValueObjectSpec(en("Fine"), List.of(Field.of("amount", BuiltinType.DECIMAL))));
        assertTrue(validator.validate(model).has(Rule.UNUSED_VALUE_OBJECT));
    }

    @Test
    void aValueObjectWithAnIdFieldLooksLikeAnEntity() {
        ContextModel model = SampleModels.library();
        model.addValueObject(new ValueObjectSpec(en("Badge"), List.of(Field.of("id", BuiltinType.UUID))));
        assertTrue(validator.validate(model).has(Rule.IDENTITY_FIELD_IN_VALUE_OBJECT));
    }

    @Test
    void anAggregateReferencingItselfByIdentityIsAWarning() {
        ContextModel model = SampleModels.library();
        model.addAggregate(new EntitySpec(en("Category"), Field.of("categoryId", BuiltinType.UUID),
                List.of(Field.of("parent", new AggregateIdRef(en("Category"))))));
        model.declareInvariant(en("Category"), new Invariant("A category is never its own parent"));

        ValidationReport report = validator.validate(model);
        assertTrue(report.has(Rule.SELF_AGGREGATE_ID_REFERENCE));
        assertFalse(report.hasErrors());
    }
}
