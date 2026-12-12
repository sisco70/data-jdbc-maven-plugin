package net.guarnie.maven.plugin.data.jdbc.postgres;

import net.guarnie.maven.plugin.data.jdbc.CompileHelper;
import net.guarnie.maven.plugin.data.jdbc.QueryHelper;
import org.apache.maven.plugin.MojoExecutionException;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for {@code extraFields} in mappings.yml, including {@code importRegistry} resolution,
 * Swagger description handling, Spring Data JDBC query compatibility, and validation rules.
 */
class ExtraFieldsIT extends AbstractPostgresIntegrationTest {
    private static final String GENERATED_DIR = GENERATED_PACKAGE_NAME.replace('.', '/');
    private static final String FIXTURE = "net.guarnie.maven.plugin.data.jdbc.fixture.";
    private static final String RECORD_KIND = FIXTURE + "RecordKind";
    private static final String MARKER = FIXTURE + "Marker";
    private static final String OTHER_MARKER = FIXTURE + "other.Marker";
    private static final String SET_CLASS = "java.util.Set";
    private static final String TRANSIENT_CLASS = "org.springframework.data.annotation.Transient";
    private static final String MAPPED_COLLECTION_CLASS = "org.springframework.data.relational.core.mapping.MappedCollection";

    private String generated(String className) throws Exception {
        Path file = outputDir.resolve(GENERATED_DIR + "/" + className + ".java");
        assertTrue(Files.exists(file), "The record for '%s' was not generated!".formatted(className));
        return Files.readString(file);
    }

    private static void assertImported(String source, String fqcn) {
        assertTrue(source.contains("import " + fqcn + ";"), "Missing import of " + fqcn + " in:\n" + source);
    }

    private static void assertNotImported(String source, String fqcn) {
        assertFalse(source.contains("import " + fqcn + ";"), "Unexpected import of " + fqcn + " in:\n" + source);
    }

    private static boolean hasMessageInChain(Throwable error, String expectedFragment) {
        Throwable cause = error;
        while (cause != null) {
            if (cause.getMessage() != null && cause.getMessage().contains(expectedFragment)) return true;
            cause = cause.getCause();
        }
        return false;
    }

    @Test
    void appendsExtraFieldsInOrderWithRegistryImportsAndSwaggerDescription() throws Exception {
        executeMojo("""
                importRegistry:
                  - "%s"
                  - "%s"
                  - "%s"
                  - "%s"
                filters:
                  include: ["table_one", "table_two"]
                tables:
                  table_one:
                    name: "FirstTable"
                    extraFields:
                      kinds:
                        type: "Set<RecordKind>"
                        annotations:
                          - '@MappedCollection(idColumn = "table_one_id")'
                          - '@Marker(note = "extra", kind = RecordKind.OTHER)'
                        description: 'Related "kinds" collection'
                      plainLabel:
                        type: "String"
                  table_two:
                    name: "SecondTable"
                """.formatted(SET_CLASS, RECORD_KIND, MARKER, MAPPED_COLLECTION_CLASS));

        String first = generated("FirstTable");
        assertImported(first, SET_CLASS);
        assertImported(first, RECORD_KIND);
        assertImported(first, MARKER);
        assertImported(first, MAPPED_COLLECTION_CLASS);
        assertTrue(first.contains("@Schema(description = \"Related \\\"kinds\\\" collection\")"),
                "Escaped @Schema description must be emitted:\n" + first);

        // Verify extraFields are appended after DB columns and preserve YAML declaration order
        int flagIdx = first.indexOf("Boolean flag");
        int kindsIdx = first.indexOf("Set<RecordKind> kinds");
        int labelIdx = first.indexOf("String plainLabel");
        assertTrue(flagIdx > 0 && kindsIdx > flagIdx && labelIdx > kindsIdx,
                "extraFields must follow DB columns in declaration order:\n" + first);

        // Unrelated table must not receive any of the registry imports
        String second = generated("SecondTable");
        assertNotImported(second, SET_CLASS);
        assertNotImported(second, RECORD_KIND);
        assertNotImported(second, MARKER);
        assertNotImported(second, MAPPED_COLLECTION_CLASS);

        assertTrue(CompileHelper.compile(outputDir), "Generated records with extraFields must compile!");
    }

    @Test
    void tableImportWinsOverRegistryForExtraFieldAnnotations() throws Exception {
        executeMojo("""
                importRegistry: ["%s"]
                filters:
                  include: ["table_one"]
                tables:
                  table_one:
                    name: "FirstTable"
                    imports: ["%s"]
                    extraFields:
                      note:
                        type: "String"
                        annotations: ["@Marker"]
                """.formatted(MARKER, OTHER_MARKER));

        String first = generated("FirstTable");
        assertImported(first, OTHER_MARKER);
        assertNotImported(first, MARKER);
        assertTrue(CompileHelper.compile(outputDir), "Generated record must compile without errors!");
    }

    @Test
    void extraFieldPopulatedFromCustomQueryAndPreservesAnnotationsAtRuntime() throws Exception {
        executeMojo("""
                importRegistry:
                  - "%s"
                filters:
                  include: ["table_one"]
                tables:
                  table_one:
                    name: "FirstTable"
                    extraFields:
                      computedLabel:
                        type: "String"
                        annotations: ["@Transient"]
                        description: "Computed at query or application level"
                """.formatted(TRANSIENT_CLASS));

        String first = generated("FirstTable");
        assertImported(first, TRANSIENT_CLASS);
        assertTrue(CompileHelper.compile(outputDir), "Generated record must compile without errors!");

        executeRecordQueryTest("FirstTable",
                "SELECT *, 'custom-value' AS computed_label FROM table_one WHERE id = ?",
                List.of(1),
                (results, recordClass) -> {
                    assertFalse(results.isEmpty(), "The query must return at least one record");
                    Object record = results.get(0);
                    assertEquals("SYSTEM_USER", QueryHelper.get(record, "type"));
                    assertEquals("custom-value", QueryHelper.get(record, "computedLabel"));

                    assertNotNull(recordClass.getDeclaredField("computedLabel")
                                    .getAnnotation(org.springframework.data.annotation.Transient.class),
                            "Extra field backing field must carry @Transient at runtime");
                    assertNotNull(recordClass.getMethod("computedLabel")
                                    .getAnnotation(org.springframework.data.annotation.Transient.class),
                            "Extra field accessor must carry @Transient at runtime");
                }
        );
    }

    @Test
    void respectsUseSwaggerFalseWithColumnCommentsAndExtraFieldDescriptions() throws Exception {
        executeMojo("""
                filters:
                  include: ["table_one"]
                tables:
                  table_one:
                    name: "FirstTable"
                    extraFields:
                      displayName:
                        type: "String"
                        description: "Should not emit @Schema when useSwagger is false"
                """, mojo -> mojo.setUseSwagger(false));

        String first = generated("FirstTable");
        assertFalse(first.contains("@Schema"), "@Schema must not be emitted when useSwagger is false:\n" + first);
        assertNotImported(first, "io.swagger.v3.oas.annotations.media.Schema");
        assertTrue(CompileHelper.compile(outputDir), "Generated record with useSwagger=false must compile!");
    }

    @Test
    void handlesEmptyMappingsAndEmptyYamlSectionsGracefully() throws Exception {
        executeMojo("""
                filters:
                  include: ["table_one"]
                tables:
                  table_one:
                    name: "FirstTable"
                    columns:
                    extraFields:
                """);

        assertTrue(CompileHelper.compile(outputDir), "Generated record must compile when optional YAML sections are empty!");
    }

    @Test
    void rejectsExtraFieldWithoutType() {
        MojoExecutionException error = assertThrows(MojoExecutionException.class, () -> executeMojo("""
                filters:
                  include: ["table_one"]
                tables:
                  table_one:
                    extraFields:
                      missingType:
                        description: "No type defined"
                """));

        assertTrue(hasMessageInChain(error, "Missing required 'type'"),
                "Expected error about missing type, got: " + error);
    }

    @Test
    void rejectsInvalidExtraFieldIdentifierOrKeyword() {
        MojoExecutionException invalidId = assertThrows(MojoExecutionException.class, () -> executeMojo("""
                filters:
                  include: ["table_one"]
                tables:
                  table_one:
                    extraFields:
                      123bad:
                        type: "String"
                """));
        assertTrue(hasMessageInChain(invalidId, "Invalid extraField name"),
                "Expected error about invalid identifier, got: " + invalidId);

        MojoExecutionException keyword = assertThrows(MojoExecutionException.class, () -> executeMojo("""
                filters:
                  include: ["table_one"]
                tables:
                  table_one:
                    extraFields:
                      class:
                        type: "String"
                """));
        assertTrue(hasMessageInChain(keyword, "Invalid extraField name"),
                "Expected error about Java keyword, got: " + keyword);
    }

    @Test
    void rejectsExtraFieldCollidingWithDatabaseColumnOrCompositePk() {
        MojoExecutionException colClash = assertThrows(MojoExecutionException.class, () -> executeMojo("""
                filters:
                  include: ["table_one"]
                tables:
                  table_one:
                    extraFields:
                      flag:
                        type: "String"
                """));
        assertTrue(hasMessageInChain(colClash, "Duplicate field name 'flag'"),
                "Expected duplicate field error for 'flag', got: " + colClash);

        MojoExecutionException compositePkClash = assertThrows(MojoExecutionException.class, () -> executeMojo("""
                filters:
                  include: ["table_four"]
                tables:
                  table_four:
                    extraFields:
                      id:
                        type: "String"
                """));
        assertTrue(hasMessageInChain(compositePkClash, "Duplicate field name 'id'"),
                "Expected duplicate field error for composite PK 'id', got: " + compositePkClash);
    }
}
