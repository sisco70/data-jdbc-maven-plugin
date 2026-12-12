package net.guarnie.maven.plugin.data.jdbc.sqlserver;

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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests against a real SQL Server 2022 container using {@code mssql-jdbc}.
 */
class SqlServerGeneratorMojoIT extends AbstractIntegrationTest {
    private static final Logger log = LoggerFactory.getLogger(SqlServerGeneratorMojoIT.class);
    private static final String GENERATED_DIR = GENERATED_PACKAGE_NAME.replace('.', '/');
    private static final String FIXTURE = "net.guarnie.maven.plugin.data.jdbc.fixture.";
    private static final String RECORD_KIND = FIXTURE + "RecordKind";
    private static final String MARKER = FIXTURE + "Marker";
    private static final String TRANSIENT_CLASS = "org.springframework.data.annotation.Transient";

    @Override
    protected JdbcDatabaseContainer<?> getContainer() {
        return SqlServerTestServer.container();
    }

    @Override
    protected String getSchemaName() {
        return SqlServerTestServer.SCHEMA;
    }

    private String generated(String relativePath) throws Exception {
        Path file = outputDir.resolve(GENERATED_DIR + "/" + relativePath);
        assertTrue(Files.exists(file), "Expected generated record '%s' was not found!".formatted(relativePath));
        return Files.readString(file);
    }

    @Test
    void generatesCompilesAndQueriesSqlServerTables() throws Exception {
        executeMojo("""
                importRegistry:
                  - "com.fasterxml.jackson.annotation.JsonIgnore"
                  - "tools.jackson.databind.JsonNode"
                filters:
                  exclude: ["flyway_schema_.*"]
                  include: ["table_one", "table_two", "table_three"]
                tables:
                  table_one:
                    name: "FirstTable"
                    columns:
                      subject:
                        description: "User UUID identifier"
                  table_two:
                    name: "SecondTable"
                    columns:
                      doc:
                        name: "document"
                      json_txt:
                        type: "JsonNode"
                  table_three:
                    subPackage: "links"
                    columns:
                      note:
                        annotations: ["@JsonIgnore"]
                """);

        String firstSource = generated("FirstTable.java");
        String secondSource = generated("SecondTable.java");
        String thirdSource = generated("links/TableThree.java");

        log.info("\n--- SQL Server FirstTable ---\n{}", firstSource);
        log.info("\n--- SQL Server SecondTable ---\n{}", secondSource);
        log.info("\n--- SQL Server TableThree ---\n{}", thirdSource);

        assertFalse(Files.exists(outputDir.resolve(GENERATED_DIR + "/TableToBeIgnored.java")));
        assertFalse(Files.exists(outputDir.resolve(GENERATED_DIR + "/FlywaySchemaHistory.java")));

        assertTrue(firstSource.contains("@Schema(description = \"User UUID identifier\")"),
                "Custom column description must be emitted:\n" + firstSource);
        assertTrue(firstSource.contains("UUID subject"),
                "UNIQUEIDENTIFIER must map to UUID:\n" + firstSource);
        assertTrue(firstSource.contains("Instant updatedAt"),
                "DATETIMEOFFSET must map to Instant:\n" + firstSource);
        assertTrue(thirdSource.contains("public record TableThreeId("),
                "Composite PK record must be generated:\n" + thirdSource);
        assertTrue(thirdSource.contains("import com.fasterxml.jackson.annotation.JsonIgnore;"));

        assertTrue(CompileHelper.compile(outputDir), "All SQL Server generated records must compile without errors!");

        executeRecordQueryTest("FirstTable",
                "SELECT * FROM app.table_one WHERE id = ?",
                List.of(1),
                (results, recordClass) -> {
                    assertEquals(1, results.size());
                    Object record = results.get(0);
                    assertEquals(1, (Integer) QueryHelper.get(record, "id"));
                    assertEquals(UUID.fromString("11111111-2222-3333-4444-555555555555"), QueryHelper.get(record, "subject"));
                    assertEquals("SYSTEM_USER", QueryHelper.get(record, "type"));
                    assertEquals(Boolean.TRUE, QueryHelper.get(record, "flag"));
                    assertEquals("Primary System", QueryHelper.get(record, "label"));
                    assertEquals(LocalDate.of(2026, 8, 16), QueryHelper.get(record, "refDate"));
                    assertEquals(LocalTime.of(8, 30, 0), QueryHelper.get(record, "refTime"));
                    assertEquals(LocalDateTime.of(2026, 8, 16, 8, 30, 0), QueryHelper.get(record, "createdAt"));
                    assertEquals(OffsetDateTime.parse("2026-08-16T08:30:00+02:00").toInstant(),
                            (Instant) QueryHelper.get(record, "updatedAt"));
                }
        );

        executeRecordQueryTest("SecondTable",
                "SELECT *, doc AS document FROM app.table_two WHERE id = ?",
                List.of(101L),
                (results, recordClass) -> {
                    assertEquals(1, results.size());
                    Object record = results.get(0);
                    assertEquals(101L, (Long) QueryHelper.get(record, "id"));
                    assertEquals(1, (Integer) QueryHelper.get(record, "idTableOne"));
                    assertEquals(200, (Integer) QueryHelper.get(record, "code"));
                    assertEquals(0, new BigDecimal("123.4500").compareTo(QueryHelper.get(record, "amount")));
                    assertEquals(0, new BigDecimal("9999.99").compareTo(QueryHelper.get(record, "budget")));
                    assertEquals(1.5d, (Double) QueryHelper.get(record, "ratio"));

                    JsonNode json = assertInstanceOf(JsonNode.class, QueryHelper.get(record, "jsonTxt"));
                    assertEquals("admin", json.get("role").asString());
                    assertTrue(json.get("active").asBoolean());

                    assertArrayEquals("Hello".getBytes(StandardCharsets.UTF_8), QueryHelper.get(record, "rawBytes"));
                    assertArrayEquals(new byte[]{1, 2, 3, 4}, QueryHelper.get(record, "document"));
                }
        );
    }

    @Test
    void supportsExtraFieldsAndImportRegistryOnSqlServer() throws Exception {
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
                        annotations: ["@Transient", '@Marker(note = "sqlserver")']
                        description: "Computed extra field"
                """.formatted(RECORD_KIND, MARKER, TRANSIENT_CLASS));

        String first = generated("FirstTable.java");
        assertTrue(first.contains("import " + RECORD_KIND + ";"));
        assertTrue(first.contains("import " + MARKER + ";"));
        assertTrue(first.contains("import " + TRANSIENT_CLASS + ";"));
        assertTrue(first.contains("@Schema(description = \"Computed extra field\")"));

        assertTrue(CompileHelper.compile(outputDir), "Generated SQL Server record with extraFields must compile!");

        executeRecordQueryTest("FirstTable",
                "SELECT *, 'computed-value' AS computed_label FROM app.table_one WHERE id = ?",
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
