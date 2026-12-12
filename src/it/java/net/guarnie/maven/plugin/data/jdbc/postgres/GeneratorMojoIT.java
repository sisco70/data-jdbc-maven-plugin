package net.guarnie.maven.plugin.data.jdbc.postgres;

import net.guarnie.maven.plugin.data.jdbc.CompileHelper;
import net.guarnie.maven.plugin.data.jdbc.QueryHelper;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;


class GeneratorMojoIT extends AbstractPostgresIntegrationTest {
    private static final Logger log = LoggerFactory.getLogger(GeneratorMojoIT.class);
    private static final DateTimeFormatter dtFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ssX");
    private static final String TABLE_NAME_1 = "FirstTable";
    private static final String TABLE_NAME_2 = "SecondTable";
    private static final String TABLE_NAME_3 = "TableThree";
    private static final String TABLE_NAME_4 = "TableFour";

    private static final String GENERATED_DIR = GENERATED_PACKAGE_NAME.replace('.', '/');


    @Test
    void testRecordFiles() throws Exception {
        String mappings = """
                filters:
                  exclude: ["flyway_schema_*"]
                  include: ["table_one", "table_two", "table_three", "table_four"]
                tables:
                  table_one:
                    name: "%s"
                  table_two:
                    name: "%s"
                  table_three:
                    subPackage: "test"
                    columns:
                      doc:
                        name: "document"
                  table_four:
                    imports: ["com.fasterxml.jackson.annotation.JsonIgnore"]
                    columns:
                      scores:
                        annotations: ["@JsonIgnore"]
                """.formatted(TABLE_NAME_1, TABLE_NAME_2);

        executeMojo(mappings);

        Path generatedFile = outputDir.resolve(GENERATED_DIR + "/" + TABLE_NAME_1 + ".java");
        assertTrue(Files.exists(generatedFile), "The record for '%s' was not generated!".formatted(TABLE_NAME_1));

        log.info("\n\n-------------------- RECORD GENERATED: {} -----------------------\n{}", TABLE_NAME_1, Files.readString(generatedFile));

        generatedFile = outputDir.resolve(GENERATED_DIR + "/" + TABLE_NAME_2 + ".java");
        assertTrue(Files.exists(generatedFile), "The record for '%s' was not generated!".formatted(TABLE_NAME_2));

        log.info("\n\n-------------------- RECORD GENERATED: {} -----------------------\n{}", TABLE_NAME_2, Files.readString(generatedFile));

        generatedFile = outputDir.resolve(GENERATED_DIR + "/test/" + TABLE_NAME_3 + ".java");
        assertTrue(Files.exists(generatedFile), "The record for '%s' was not generated!".formatted(TABLE_NAME_3));

        log.info("\n\n-------------------- RECORD GENERATED: {} -----------------------\n{}", TABLE_NAME_3, Files.readString(generatedFile));

        generatedFile = outputDir.resolve(GENERATED_DIR + "/" + TABLE_NAME_4 + ".java");
        assertTrue(Files.exists(generatedFile), "The record for '%s' was not generated!".formatted(TABLE_NAME_4));

        log.info("\n\n-------------------- RECORD GENERATED: {} -----------------------\n{}", TABLE_NAME_4, Files.readString(generatedFile));

        generatedFile = outputDir.resolve(GENERATED_DIR + "/TableToBeIgnored.java");
        assertFalse(Files.exists(generatedFile), "The record for 'TableToBeIgnored.java' must not be generated!");

        generatedFile = outputDir.resolve(GENERATED_DIR + "/FlywaySchemaHistory.java");
        assertFalse(Files.exists(generatedFile), "The record for 'FlywaySchemaHistory.java' must not be generated!");

        boolean isCompiled = CompileHelper.compile(outputDir);
        assertTrue(isCompiled, "The generated Java files must compile without errors!");

        log.info("\n\n-------------------- ALL RECORD COMPILED -----------------------");

        executeRecordQueryTest(TABLE_NAME_1,
                "SELECT * FROM table_one WHERE id = ?",
                List.of(1),
                (results, recordClass) -> {
                    assertFalse(results.isEmpty(), "The query must return at least one record");

                    Object record = results.get(0);

                    assertEquals("SYSTEM_USER", QueryHelper.get(record, "type"));
                    assertTrue((boolean) QueryHelper.get(record, "flag"));
                }
        );

        executeRecordQueryTest(TABLE_NAME_2,
                "SELECT * FROM table_two WHERE code = ?",
                List.of(404),
                (results, recordClass) -> {
                    assertFalse(results.isEmpty(), "The query must return at least one record");

                    Object record = results.get(0);
                    OffsetDateTime offsetDateTime = OffsetDateTime.parse("9999-12-31 01:00:00+01", dtFormatter);

                    assertEquals(offsetDateTime.toInstant(), QueryHelper.get(record, "dateEnd"));
                }
        );
    }

    @Test
    void testIncludeViewsFlag() throws Exception {
        String mappings = """
                filters:
                  include: ["table_one_view"]
                """;

        // Default (includeViews = false): views must be skipped
        executeMojo(mappings);
        Path viewFile = outputDir.resolve(GENERATED_DIR + "/TableOneView.java");
        assertFalse(Files.exists(viewFile), "Views must be skipped when includeViews is false");

        // Opt-in (includeViews = true): view is generated, compiles, and can be queried
        executeMojo(mappings, mojo -> mojo.setIncludeViews(true));
        assertTrue(Files.exists(viewFile), "View record must be generated when includeViews is true");

        String viewSource = Files.readString(viewFile);
        assertTrue(viewSource.contains("@Schema(description = \"Active entries from table_one.\")"));
        assertFalse(viewSource.contains("@Id"), "Views without primary key must not emit @Id");
        assertTrue(CompileHelper.compile(outputDir), "Generated view record must compile without errors!");

        executeRecordQueryTest("TableOneView",
                "SELECT * FROM table_one_view WHERE id = ?",
                List.of(1),
                (results, recordClass) -> {
                    assertEquals(1, results.size());
                    assertEquals("SYSTEM_USER", QueryHelper.get(results.get(0), "type"));
                    assertEquals(Boolean.TRUE, QueryHelper.get(results.get(0), "flag"));
                }
        );
    }

}