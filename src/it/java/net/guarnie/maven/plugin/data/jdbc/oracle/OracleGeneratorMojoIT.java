package net.guarnie.maven.plugin.data.jdbc.oracle;

import net.guarnie.maven.plugin.data.jdbc.AbstractIntegrationTest;
import net.guarnie.maven.plugin.data.jdbc.CompileHelper;
import net.guarnie.maven.plugin.data.jdbc.QueryHelper;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.testcontainers.containers.JdbcDatabaseContainer;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests against a real Oracle container using {@code ojdbc17} and an Oracle 19c-compatible schema.
 */
class OracleGeneratorMojoIT extends AbstractIntegrationTest {
    private static final Logger log = LoggerFactory.getLogger(OracleGeneratorMojoIT.class);
    private static final String GENERATED_DIR = GENERATED_PACKAGE_NAME.replace('.', '/');
    private static final String FIXTURE = "net.guarnie.maven.plugin.data.jdbc.fixture.";
    private static final String RECORD_KIND = FIXTURE + "RecordKind";
    private static final String MARKER = FIXTURE + "Marker";
    private static final String TRANSIENT_CLASS = "org.springframework.data.annotation.Transient";

    @Override
    protected JdbcDatabaseContainer<?> getContainer() {
        return OracleTestServer.container();
    }

    @Override
    protected String getSchemaName() {
        // Lowercase intentionally to verify TypeMapperFactory uppercases Oracle's schema pattern
        return getContainer().getUsername();
    }

    private String generated(String relativePath) throws Exception {
        Path file = outputDir.resolve(GENERATED_DIR + "/" + relativePath);
        assertTrue(Files.exists(file), "Expected generated record '%s' was not found!".formatted(relativePath));
        return Files.readString(file);
    }

    @Test
    void generatesCompilesAndQueriesOracleTables() throws Exception {
        executeMojo("""
                importRegistry:
                  - "com.fasterxml.jackson.annotation.JsonIgnore"
                  - "tools.jackson.databind.JsonNode"
                filters:
                  exclude: ["flyway_schema_.*"]
                  include: ["TABLE_ONE", "TABLE_TWO", "TABLE_THREE"]
                tables:
                  TABLE_ONE:
                    name: "FirstTable"
                  TABLE_TWO:
                    name: "SecondTable"
                    columns:
                      DOC:
                        name: "document"
                      JSON_TXT:
                        type: "JsonNode"
                  TABLE_THREE:
                    subPackage: "links"
                    columns:
                      NOTE:
                        annotations: ["@JsonIgnore"]
                """);

        String firstSource = generated("FirstTable.java");
        String secondSource = generated("SecondTable.java");
        String thirdSource = generated("links/TableThree.java");

        log.info("\n--- Oracle FirstTable ---\n{}", firstSource);
        log.info("\n--- Oracle SecondTable ---\n{}", secondSource);
        log.info("\n--- Oracle TableThree ---\n{}", thirdSource);

        assertFalse(Files.exists(outputDir.resolve(GENERATED_DIR + "/TableToBeIgnored.java")));
        assertFalse(Files.exists(outputDir.resolve(GENERATED_DIR + "/FlywaySchemaHistory.java")));

        // Verify remarksReporting=true extracted table/column comments and composite PK was generated
        assertTrue(firstSource.contains("@Schema(description = \"Reference table storing classification types and status flags.\")"),
                "Oracle table comment must be extracted:\n" + firstSource);
        assertTrue(thirdSource.contains("public record TableThreeId("),
                "Composite PK record must be generated:\n" + thirdSource);
        assertTrue(thirdSource.contains("import com.fasterxml.jackson.annotation.JsonIgnore;"));

        assertTrue(CompileHelper.compile(outputDir), "All Oracle generated records must compile without errors!");

        executeRecordQueryTest("FirstTable",
                "SELECT * FROM table_one WHERE id = ?",
                List.of(1),
                (results, recordClass) -> {
                    assertEquals(1, results.size());
                    Object record = results.get(0);
                    assertEquals(1, (Integer) QueryHelper.get(record, "id"));
                    assertEquals("SYSTEM_USER", QueryHelper.get(record, "type"));
                    assertEquals(1, (Integer) QueryHelper.get(record, "activeFlag"));
                    assertEquals("Primary System", QueryHelper.get(record, "label"));
                    assertNotNull(QueryHelper.get(record, "refDate"));
                    assertEquals(LocalDateTime.of(2026, 8, 16, 8, 30, 0), QueryHelper.get(record, "createdAt"));
                    assertEquals(OffsetDateTime.parse("2026-08-16T08:30:00+02:00").toInstant(),
                            (Instant) QueryHelper.get(record, "updatedAt"));
                }
        );

        executeRecordQueryTest("SecondTable",
                "SELECT t.*, t.doc AS document FROM table_two t WHERE t.id = ?",
                List.of(101L),
                (results, recordClass) -> {
                    assertEquals(1, results.size());
                    Object record = results.get(0);
                    assertEquals(101L, (Long) QueryHelper.get(record, "id"));
                    assertEquals(1, (Integer) QueryHelper.get(record, "idTableOne"));
                    assertEquals(200, (Integer) QueryHelper.get(record, "smallCode"));
                    assertEquals(0, new BigDecimal("123.4500").compareTo(QueryHelper.get(record, "amount")));
                    assertEquals(new BigDecimal("12345678901234567890"), QueryHelper.get(record, "hugeCounter"));
                    assertEquals("Detailed CLOB notes", QueryHelper.get(record, "notes"));

                    JsonNode json = assertInstanceOf(JsonNode.class, QueryHelper.get(record, "jsonTxt"));
                    assertEquals("admin", json.get("role").asString());
                    assertTrue(json.get("active").asBoolean());

                    assertArrayEquals("Hello".getBytes(StandardCharsets.UTF_8), QueryHelper.get(record, "rawBytes"));
                    assertArrayEquals(new byte[]{1, 2, 3, 4}, QueryHelper.get(record, "document"));
                }
        );
    }

    @Test
    void supportsExtraFieldsAndImportRegistryOnOracle() throws Exception {
        executeMojo("""
                importRegistry:
                  - "%s"
                  - "%s"
                  - "%s"
                filters:
                  include: ["TABLE_ONE"]
                tables:
                  TABLE_ONE:
                    name: "FirstTable"
                    columns:
                      TYPE:
                        type: "RecordKind"
                    extraFields:
                      computedLabel:
                        type: "String"
                        annotations: ["@Transient", '@Marker(note = "oracle")']
                        description: "Computed extra field"
                """.formatted(RECORD_KIND, MARKER, TRANSIENT_CLASS));

        String first = generated("FirstTable.java");
        assertTrue(first.contains("import " + RECORD_KIND + ";"));
        assertTrue(first.contains("import " + MARKER + ";"));
        assertTrue(first.contains("import " + TRANSIENT_CLASS + ";"));
        assertTrue(first.contains("@Schema(description = \"Computed extra field\")"));

        assertTrue(CompileHelper.compile(outputDir), "Generated Oracle record with extraFields must compile!");

        executeRecordQueryTest("FirstTable",
                "SELECT t.*, 'computed-value' AS computed_label FROM table_one t WHERE t.id = ?",
                List.of(1),
                (results, recordClass) -> {
                    assertEquals(1, results.size());
                    Object record = results.get(0);
                    assertEquals("SYSTEM_USER", QueryHelper.get(record, "type").toString());
                    assertEquals("computed-value", QueryHelper.get(record, "computedLabel"));
                }
        );
    }
}
