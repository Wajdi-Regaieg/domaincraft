package com.domaincraft.domain.service;

import com.domaincraft.domain.SampleModels;
import com.domaincraft.domain.model.BuiltinType;
import com.domaincraft.domain.model.ContextModel;
import com.domaincraft.domain.model.ContextName;
import com.domaincraft.domain.model.EntitySpec;
import com.domaincraft.domain.model.EventSpec;
import com.domaincraft.domain.model.Field;
import com.domaincraft.domain.model.FieldType;
import com.domaincraft.domain.model.FieldType.AggregateIdRef;
import com.domaincraft.domain.model.FieldType.ListOf;
import com.domaincraft.domain.model.FieldType.ValueObjectRef;
import com.domaincraft.domain.model.Invariant;
import com.domaincraft.domain.model.PackageName;
import com.domaincraft.domain.model.ValueObjectSpec;
import org.junit.jupiter.api.Test;

import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static com.domaincraft.domain.SampleModels.en;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JavaSkeletonGeneratorTest {

    private static final String BASE = "src/main/java/com/example/library/";

    private final JavaSkeletonGenerator generator = new JavaSkeletonGenerator();

    private static String content(List<GeneratedFile> files, String path) {
        return files.stream().filter(f -> f.path().equals(path)).findFirst()
                .orElseThrow(() -> new AssertionError("Not generated: " + path)).content();
    }

    @Test
    void generatesOneFilePerElementAndARepositoryPerRootOnly() {
        List<String> paths = generator.generate(SampleModels.library()).stream().map(GeneratedFile::path).toList();

        assertTrue(paths.contains(BASE + "book/Book.java"));
        assertTrue(paths.contains(BASE + "book/BookCopy.java"));
        assertTrue(paths.contains(BASE + "book/BookRepository.java"));
        assertTrue(paths.contains(BASE + "loan/LoanRepository.java"));
        assertTrue(paths.contains(BASE + "valueobjects/Isbn.java"));
        assertTrue(paths.contains(BASE + "domainevents/DomainEvent.java"));
        assertTrue(paths.contains(BASE + "domainevents/BookBorrowed.java"));
        assertFalse(paths.contains(BASE + "book/BookCopyRepository.java"), "children have no repository");
    }

    @Test
    void invariantsBecomeJavadocOnTheAggregateRoot() {
        String book = content(generator.generate(SampleModels.library()), BASE + "book/Book.java");
        assertTrue(book.contains("The number of available copies is never negative"));
        assertTrue(book.contains("Aggregate root Book"));
    }

    @Test
    void aReferenceToAnotherAggregateBecomesItsIdentityType() {
        String loan = content(generator.generate(SampleModels.library()), BASE + "loan/Loan.java");
        assertTrue(loan.contains("private Isbn book;"), loan);
        assertTrue(loan.contains("private MemberId member;"), loan);
    }

    @Test
    void generatedCodeCompiles() throws IOException {
        assertCompiles(generator.generate(SampleModels.library()));
    }

    @Test
    void generatedCodeCompilesWithEveryTypeAndCollection() throws IOException {
        ContextModel m = ContextModel.create(new ContextName("Billing"), new PackageName("com.example.billing"));
        m.addValueObject(new ValueObjectSpec(en("Money"),
                List.of(Field.of("amount", BuiltinType.DECIMAL), Field.of("currency", BuiltinType.STRING))));
        m.addAggregate(new EntitySpec(en("Customer"), Field.of("email", BuiltinType.STRING),
                List.of(Field.of("name", BuiltinType.STRING))));
        m.declareInvariant(en("Customer"), new Invariant("An email identifies one customer (a < b && c > d */)"));
        m.addAggregate(new EntitySpec(en("Invoice"), Field.of("invoiceId", BuiltinType.LONG),
                List.of(Field.of("issuedOn", BuiltinType.DATE),
                        Field.of("createdAt", BuiltinType.INSTANT),
                        Field.of("paid", BuiltinType.BOOLEAN),
                        Field.of("trackingId", BuiltinType.UUID),
                        Field.of("total", new ValueObjectRef(en("Money"))),
                        Field.of("lines", new ListOf(new ValueObjectRef(en("Money")))),
                        Field.of("tags", new ListOf(FieldType.builtin(BuiltinType.STRING))),
                        Field.of("customers", new ListOf(new AggregateIdRef(en("Customer")))))));
        m.declareInvariant(en("Invoice"), new Invariant("The total equals the sum of the lines"));
        m.addEvent(new EventSpec(en("InvoiceIssued"), en("Invoice"),
                List.of(Field.of("invoiceId", BuiltinType.LONG),
                        Field.of("when", BuiltinType.INSTANT),
                        Field.of("customers", new ListOf(new AggregateIdRef(en("Customer")))))));
        m.addEvent(new EventSpec(en("InvoiceVoided"), en("Invoice"), List.of()));

        assertTrue(new ModelValidator().validate(m).violations().isEmpty());
        assertCompiles(generator.generate(m));
    }

    /** Writes the generated sources to a temp folder and compiles them with the JDK compiler. */
    private static void assertCompiles(List<GeneratedFile> files) throws IOException {
        Path root = Files.createTempDirectory("domaincraft-generated");
        List<File> sources = new ArrayList<>();
        for (GeneratedFile generated : files) {
            Path path = root.resolve(generated.path());
            Files.createDirectories(path.getParent());
            Files.writeString(path, generated.content(), StandardCharsets.UTF_8);
            sources.add(path.toFile());
        }

        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull(compiler, "These tests need a JDK (a JRE has no compiler)");
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        try (StandardJavaFileManager fileManager =
                     compiler.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8)) {
            Path out = Files.createDirectories(root.resolve("out"));
            boolean ok = compiler.getTask(null, fileManager, diagnostics, List.of("-d", out.toString()), null,
                    fileManager.getJavaFileObjectsFromFiles(sources)).call();
            assertTrue(ok, diagnostics.getDiagnostics().toString());
        }
    }
}
