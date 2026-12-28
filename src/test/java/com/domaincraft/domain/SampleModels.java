package com.domaincraft.domain;

import com.domaincraft.domain.model.BuiltinType;
import com.domaincraft.domain.model.ContextModel;
import com.domaincraft.domain.model.ContextName;
import com.domaincraft.domain.model.ElementName;
import com.domaincraft.domain.model.EntitySpec;
import com.domaincraft.domain.model.EventSpec;
import com.domaincraft.domain.model.Field;
import com.domaincraft.domain.model.FieldType.AggregateIdRef;
import com.domaincraft.domain.model.FieldType.EntityRef;
import com.domaincraft.domain.model.FieldType.ListOf;
import com.domaincraft.domain.model.FieldType.ValueObjectRef;
import com.domaincraft.domain.model.Invariant;
import com.domaincraft.domain.model.PackageName;
import com.domaincraft.domain.model.ValueObjectSpec;

import java.util.List;

/** Ready-made models used by the tests. */
public final class SampleModels {

    private SampleModels() {
    }

    public static ElementName en(String value) {
        return new ElementName(value);
    }

    /** A small, clean "Library Loans" context: 3 aggregates, 3 value objects, 3 events. */
    public static ContextModel library() {
        ContextModel m = ContextModel.create(new ContextName("Library Loans"), new PackageName("com.example.library"));

        m.addValueObject(new ValueObjectSpec(en("Isbn"), List.of(Field.of("value", BuiltinType.STRING))));
        m.addValueObject(new ValueObjectSpec(en("MemberId"), List.of(Field.of("value", BuiltinType.UUID))));
        m.addValueObject(new ValueObjectSpec(en("LoanPeriod"),
                List.of(Field.of("startDate", BuiltinType.DATE), Field.of("dueDate", BuiltinType.DATE))));

        m.addAggregate(new EntitySpec(en("Book"), Field.of("isbn", new ValueObjectRef(en("Isbn"))),
                List.of(Field.of("title", BuiltinType.STRING),
                        Field.of("availableCopies", BuiltinType.INTEGER),
                        Field.of("copies", new ListOf(new EntityRef(en("BookCopy")))))));
        m.addChildEntity(en("Book"), new EntitySpec(en("BookCopy"), Field.of("copyId", BuiltinType.UUID),
                List.of(Field.of("condition", BuiltinType.STRING))));
        m.declareInvariant(en("Book"), new Invariant("The number of available copies is never negative"));

        m.addAggregate(new EntitySpec(en("Member"), Field.of("memberId", new ValueObjectRef(en("MemberId"))),
                List.of(Field.of("fullName", BuiltinType.STRING), Field.of("email", BuiltinType.STRING))));
        m.declareInvariant(en("Member"), new Invariant("Two members never share the same email"));

        m.addAggregate(new EntitySpec(en("Loan"), Field.of("loanId", BuiltinType.UUID),
                List.of(Field.of("book", new AggregateIdRef(en("Book"))),
                        Field.of("member", new AggregateIdRef(en("Member"))),
                        Field.of("period", new ValueObjectRef(en("LoanPeriod"))),
                        Field.of("returned", BuiltinType.BOOLEAN))));
        m.declareInvariant(en("Loan"), new Invariant("The due date is after the start date of the loan"));

        m.addEvent(new EventSpec(en("MemberRegistered"), en("Member"),
                List.of(Field.of("memberId", new ValueObjectRef(en("MemberId"))))));
        m.addEvent(new EventSpec(en("BookBorrowed"), en("Loan"),
                List.of(Field.of("loanId", BuiltinType.UUID), Field.of("book", new AggregateIdRef(en("Book"))))));
        m.addEvent(new EventSpec(en("BookReturned"), en("Loan"), List.of(Field.of("loanId", BuiltinType.UUID))));
        return m;
    }
}
