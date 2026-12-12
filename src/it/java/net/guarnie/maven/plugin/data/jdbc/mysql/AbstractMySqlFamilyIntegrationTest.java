package net.guarnie.maven.plugin.data.jdbc.mysql;

import net.guarnie.maven.plugin.data.jdbc.AbstractIntegrationTest;
import net.guarnie.maven.plugin.data.jdbc.CompileHelper;
import net.guarnie.maven.plugin.data.jdbc.QueryHelper;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Shared integration tests for MySQL and MariaDB: both databases share the same schema, migrations,
 * and {@code MySqlTypeMapper}, while each subclass binds its own Testcontainers server and JDBC driver.
 */
public abstract class AbstractMySqlFamilyIntegrationTest extends AbstractIntegrationTest {
    private static final Logger log = LoggerFactory.getLogger(AbstractMySqlFamilyIntegrationTest.class);
    private static final String GENERATED_DIR = GENERATED_PACKAGE_NAME.replace('.', '/');
    private static final String FIXTURE = "net.guarnie.maven.plugin.data.jdbc.fixture.";
    private static final String RECORD_KIND = FIXTURE + "RecordKind";
    private static final String MARKER = FIXTURE + "Marker";
    private static final String TRANSIENT_CLASS = "org.springframework.data.annotation.Transient";

    @Override
    protected String getSchemaName() {
        return "test_db";
    }

    /**
     * MySQL exposes a native {@code JSON} type (mapped to {@code JsonNode}), whereas MariaDB stores
     * {@code JSON} as an alias for {@code LONGTEXT} (mapped to {@code String}).
     */
    protected boolean expectsNativeJsonNode() {
        return false;
    }

    private String generated(String relativePath) throws Exception {
        Path file = outputDir.resolve(GENERATED_DIR + "/" + relativePath);
        assertTrue(Files.exists(file), "Expected generated record '%s' was not found!".formatted(relativePath));
        return Files.readString(file);
    }

    @Test
    void generatesCompilesAndQueriesMySqlFamilyTables() throws Exception {
        executeMojo("""
                importRegistry:
                  - "com.fasterxml.jackson.annotation.JsonIgnore"
                filters:
                  exclude: ["flyway_schema_.*"]
                  include: ["table_one", "table_two", "table_three", "table_four"]
                tables:
                  table_one:
                    name: "FirstTable"
                  table_two:
                    name: "SecondTable"
                  table_three:
                    columns:
                      doc:
                        name: "document"
                  table_four:
                    subPackage: "links"
                    columns:
                      note:
                        annotations: ["@JsonIgnore"]
                """);

        String firstSource = generated("FirstTable.java");
        String secondSource = generated("SecondTable.java");
        String thirdSource = generated("TableThree.java");
        String fourthSource = generated("links/TableFour.java");

        log.info("\n--- FirstTable ---\n{}", firstSource);
        log.info("\n--- SecondTable ---\n{}", secondSource);
        log.info("\n--- TableThree ---\n{}", thirdSource);
        log.info("\n--- TableFour ---\n{}", fourthSource);

        assertFalse(Files.exists(outputDir.resolve(GENERATED_DIR + "/TableToBeIgnored.java")));
        assertFalse(Files.exists(outputDir.resolve(GENERATED_DIR + "/FlywaySchemaHistory.java")));

        // Verify table/column comments and composite PK generation
        assertTrue(firstSource.contains("@Schema(description = \"Reference table storing classification types and system status flags.\")"),
                "Table comment must be extracted from metadata:\n" + firstSource);
        assertTrue(fourthSource.contains("public record TableFourId("),
                "Composite PK record must be generated:\n" + fourthSource);
        assertTrue(fourthSource.contains("import com.fasterxml.jackson.annotation.JsonIgnore;"),
                "importRegistry entry must be imported where used:\n" + fourthSource);

        assertTrue(CompileHelper.compile(outputDir), "All generated records must compile without errors!");

        executeRecordQueryTest("FirstTable",
                "SELECT * FROM table_one WHERE id = ?",
                List.of(1),
                (results, recordClass) -> {
                    assertEquals(1, results.size());
                    Object record = results.get(0);
                    assertEquals("SYSTEM_USER", QueryHelper.get(record, "type"));
                    assertEquals(Boolean.TRUE, QueryHelper.get(record, "flag"));
                    assertEquals("HIGH", QueryHelper.get(record, "priority"));
                    assertNotNull(QueryHelper.get(record, "refYear"));
                }
        );

        executeRecordQueryTest("SecondTable",
                "SELECT * FROM table_two WHERE id = ?",
                List.of(101),
                (results, recordClass) -> {
                    assertEquals(1, results.size());
                    Object record = results.get(0);
                    assertEquals(3_000_000_000L, (Long) QueryHelper.get(record, "unsignedCode"));
                    assertEquals(new BigInteger("18446744073709551615"), QueryHelper.get(record, "bigCounter"));
                    assertEquals(LocalDate.of(2026, 8, 16), QueryHelper.get(record, "createdDate"));
                    assertEquals(LocalTime.of(8, 30, 0), QueryHelper.get(record, "createdTime"));
                    assertEquals(LocalDateTime.of(2026, 8, 16, 8, 30, 0), QueryHelper.get(record, "createdAt"));
                    assertInstanceOf(Instant.class, QueryHelper.get(record, "updatedAt"));

                    Object json = QueryHelper.get(record, "jsonData");
                    assertNotNull(json, "JSON field must be populated");
                    if (expectsNativeJsonNode()) {
                        JsonNode node = assertInstanceOf(JsonNode.class, json);
                        assertEquals("admin", node.get("role").asString());
                        assertTrue(node.get("active").asBoolean());
                    } else {
                        String raw = assertInstanceOf(String.class, json);
                        assertTrue(raw.contains("\"admin\""));
                    }
                }
        );

        executeRecordQueryTest("TableThree",
                "SELECT *, doc AS document FROM table_three WHERE id = ?",
                List.of(1),
                (results, recordClass) -> {
                    assertEquals(1, results.size());
                    Object record = results.get(0);
                    assertEquals(0, new BigDecimal("123.4500").compareTo(QueryHelper.get(record, "price")));
                    assertEquals(1.5f, (Float) QueryHelper.get(record, "ratio"));
                    assertEquals(98765.4321d, (Double) QueryHelper.get(record, "preciseRatio"));
                    assertEquals(Boolean.TRUE, QueryHelper.get(record, "singleBit"));
                    assertNotNull((byte[]) QueryHelper.get(record, "bitMask"));
                    assertArrayEquals("Hello".getBytes(StandardCharsets.UTF_8), QueryHelper.get(record, "rawBytes"));
                    assertArrayEquals(new byte[]{1, 2, 3, 4}, QueryHelper.get(record, "document"));
                    assertNotNull((byte[]) QueryHelper.get(record, "location"));
                }
        );
    }

    @Test
    void supportsExtraFieldsAndImportRegistry() throws Exception {
        executeMojo("""
                importRegistry:
                  - "%s"
                  - "%s"
                  - "%s"
                filters:
                  include: ["table_one"]
                tables:
                  table_one:
                    name: "FirstTable"
                    columns:
                      type:
                        type: "RecordKind"
                    extraFields:
                      computedLabel:
                        type: "String"
                        annotations: ["@Transient", '@Marker(note = "mysql")']
                        description: "Computed extra field"
                """.formatted(RECORD_KIND, MARKER, TRANSIENT_CLASS));

        String first = generated("FirstTable.java");
        assertTrue(first.contains("import " + RECORD_KIND + ";"));
        assertTrue(first.contains("import " + MARKER + ";"));
        assertTrue(first.contains("import " + TRANSIENT_CLASS + ";"));
        assertTrue(first.contains("@Schema(description = \"Computed extra field\")"));

        assertTrue(CompileHelper.compile(outputDir), "Generated record with extraFields must compile!");

        executeRecordQueryTest("FirstTable",
                "SELECT *, 'computed-value' AS computed_label FROM table_one WHERE id = ?",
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
