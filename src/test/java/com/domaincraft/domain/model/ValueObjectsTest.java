package com.domaincraft.domain.model;

import com.domaincraft.domain.exception.DomainException;
import com.domaincraft.domain.model.FieldType.AggregateIdRef;
import com.domaincraft.domain.model.FieldType.ListOf;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Value objects validate themselves: an invalid one can never exist. */
class ValueObjectsTest {

    @Test
    void elementNameAcceptsPascalCaseAndTrims() {
        assertEquals("BookCopy", new ElementName("  BookCopy ").value());
    }

    @Test
    void elementNameRejectsBadNames() {
        assertThrows(DomainException.class, () -> new ElementName("book"));
        assertThrows(DomainException.class, () -> new ElementName("Book Copy"));
        assertThrows(DomainException.class, () -> new ElementName("Book-Copy"));
        assertThrows(DomainException.class, () -> new ElementName(""));
        assertThrows(DomainException.class, () -> new ElementName(null));
    }

    @Test
    void elementNameRejectsNamesThatWouldClashWithGeneratedCode() {
        assertThrows(DomainException.class, () -> new ElementName("List"));
        assertThrows(DomainException.class, () -> new ElementName("DomainEvent"));
    }

    @Test
    void fieldNameRejectsJavaKeywordsAndObjectMethods() {
        assertThrows(DomainException.class, () -> new FieldName("class"));
        assertThrows(DomainException.class, () -> new FieldName("hashCode"));
        assertThrows(DomainException.class, () -> new FieldName("Title"));
        assertEquals("title", new FieldName("title").value());
    }

    @Test
    void packageNameNeedsLowercaseSegments() {
        assertEquals("com.example.library", new PackageName("com.example.library").value());
        assertThrows(DomainException.class, () -> new PackageName("Com.Example"));
        assertThrows(DomainException.class, () -> new PackageName("com..example"));
        assertThrows(DomainException.class, () -> new PackageName("com.class.example"));
    }

    @Test
    void invariantAndContextNameNeedText() {
        assertThrows(DomainException.class, () -> new Invariant("   "));
        assertThrows(DomainException.class, () -> new ContextName(""));
    }

    @Test
    void valueObjectsAreComparedByTheirAttributes() {
        assertEquals(new ElementName("Book"), new ElementName("Book"));
        assertEquals(Field.of("title", BuiltinType.STRING), Field.of("title", BuiltinType.STRING));
    }

    @Test
    void anEntityMustHaveASimpleIdentity() {
        assertThrows(DomainException.class, () -> new EntitySpec(new ElementName("Shelf"),
                Field.of("ids", new ListOf(FieldType.builtin(BuiltinType.UUID))), List.of()));
        assertThrows(DomainException.class, () -> new EntitySpec(new ElementName("Shelf"),
                Field.of("owner", new AggregateIdRef(new ElementName("Member"))), List.of()));
    }

    @Test
    void anEntityCannotHaveTwoFieldsWithTheSameName() {
        assertThrows(DomainException.class, () -> new EntitySpec(new ElementName("Shelf"),
                Field.of("shelfId", BuiltinType.UUID), List.of(Field.of("shelfId", BuiltinType.STRING))));
    }

    @Test
    void aValueObjectNeedsAtLeastOneField() {
        assertThrows(DomainException.class, () -> new ValueObjectSpec(new ElementName("Empty"), List.of()));
    }

    @Test
    void nestedListsAreRejected() {
        assertThrows(DomainException.class,
                () -> new ListOf(new ListOf(FieldType.builtin(BuiltinType.STRING))));
    }
}
