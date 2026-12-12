/*
 * Copyright © 2026 Francesco Guarnieri
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package net.guarnie.maven.plugin.data.jdbc;


import com.github.jknack.handlebars.Handlebars;
import com.github.jknack.handlebars.Template;
import com.github.jknack.handlebars.helper.ConditionalHelpers;
import com.github.jknack.handlebars.io.ClassPathTemplateLoader;
import com.github.jknack.handlebars.io.FileTemplateLoader;
import com.github.jknack.handlebars.io.TemplateLoader;
import net.guarnie.maven.plugin.data.jdbc.configs.ColumnConfig;
import net.guarnie.maven.plugin.data.jdbc.configs.TableConfig;
import net.guarnie.maven.plugin.data.jdbc.types.AbstractTypeMapper;
import net.guarnie.maven.plugin.data.jdbc.types.TypeMapperFactory;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.Constructor;

import javax.lang.model.SourceVersion;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static java.util.Map.entry;

/**
 * Maven plugin for generating records for Spring Data JDBC.
 */
@Mojo(name = "generate-records", defaultPhase = LifecyclePhase.GENERATE_SOURCES)
@SuppressWarnings("unused")
public class GeneratorMojo extends AbstractMojo {
    private static final Logger log = LoggerFactory.getLogger(GeneratorMojo.class);

    private static final int MAX_VALIDATED_SIZE = 32768;
    private static final DateTimeFormatter DATE_TIME_ISO_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String OFFSET_DATETIME_CLASS = "java.time.OffsetDateTime";
    private static final String INSTANT_CLASS = "java.time.Instant";

    private static final String JSON_NODE_JACKSON3_PACKAGE = "tools.jackson.databind.JsonNode";
    private static final String JSON_NODE_JACKSON_PACKAGE = "com.fasterxml.jackson.databind.JsonNode";

    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");
    private static final Pattern QUALIFIED_TYPE_PATTERN = Pattern.compile("(?:[A-Za-z_$][\\w$]*\\.)+[A-Za-z_$][\\w$]*");

    private static final String CORE_PACKAGE_PREFIX = "java.lang.";
    private static final String HBS_EXTENSION = ".hbs";
    private static final String TPL_TABLE_RECORD = "table-record";

    /**
     * Path to the .env file containing database connection properties.
     */
    @Parameter(defaultValue = "${project.basedir}/.env")
    private Path envPath;

    /**
     * Path to the YAML file containing custom table and column mappings.
     */
    @Parameter
    private Path mappingsPath;

    /**
     * The package name for the generated Java records.
     */
    @Parameter(required = true)
    private String packageName;

    /**
     * The output directory for the generated Java source files.
     */
    @Parameter(defaultValue = "${project.build.directory}/generated-sources/jdbc-records")
    private Path outputPath;

    /**
     * Whether to use OffsetDateTime instead of Instant for timestamp with timezone fields.
     */
    @Parameter(defaultValue = "false")
    private boolean useOffsetDateTime = false;

    /**
     * Include swagger annotations that use field and table descriptions.
     */
    @Parameter(defaultValue = "true")
    private boolean useSwagger = true;

    /**
     * Includes Jakarta Validation annotations that refer to fields and tables.
     */
    @Parameter(defaultValue = "true")
    private boolean useJakartaValidation = true;

    /**
     * Indicates whether Jackson 3 should be used for JSON processing.
     * Default value: {@code true}
     */
    @Parameter(defaultValue = "true")
    private boolean useJackson3 = true;

    /**
     * Indicates whether to force the use of the @Table annotation even in the absence of a specific mapping with name
     * Default value: {@code false}
     */
    @Parameter(defaultValue = "false")
    private boolean forceTableAnnotation;

    /**
     * Indicates whether database views should be reverse-engineered in addition to tables.
     * Default value: {@code false}
     */
    @Parameter(defaultValue = "false")
    private boolean includeViews = false;

    /**
     * Path to a directory containing custom Handlebars templates.
     */
    @Parameter
    private Path templatesPath;

    /**
     * Loaded generator mappings configuration.
     */
    private GeneratorMappings mappings;

    /**
     * The Handlebars template used for record generation.
     */
    private Template template;


    /**
     * Default constructor
     */
    public GeneratorMojo() {
    }

    /**
     * Entry point for the Mojo execution.
     * @throws MojoExecutionException If generation fails.
     */
    @Override
    public void execute() throws MojoExecutionException {
        log.info("Starting Spring Data JDBC Record Generation");
        template = loadTemplate(templatesPath);
        mappings = loadMappings(mappingsPath);
        Properties dbEnv = loadEnv(envPath);

        TypeMapperFactory.FactoryResult result = TypeMapperFactory.create(dbEnv,
                useOffsetDateTime? OFFSET_DATETIME_CLASS : INSTANT_CLASS,
                useJackson3? JSON_NODE_JACKSON3_PACKAGE : JSON_NODE_JACKSON_PACKAGE
        );

        String generationDate = LocalDateTime.now().format(DATE_TIME_ISO_FORMAT);
        String[] tableTypes = includeViews ? new String[]{"TABLE", "VIEW"} : new String[]{"TABLE"};

        try (Connection conn = DriverManager.getConnection(result.dbUrl(), result.properties())) {
            AbstractTypeMapper mapper = result.mapper();
            DatabaseMetaData meta = conn.getMetaData();
            try (ResultSet rsTables = meta.getTables(mapper.getCatalog(), mapper.getSchemaPattern(), "%", tableTypes)) {
                while (rsTables.next()) {
                    String tableName = rsTables.getString("TABLE_NAME");
                    String tableComment = cleanDBRemark(rsTables.getString("REMARKS"));
                    if (mappings.shouldProcessTable(tableName)) {
                        generateRecordFile(meta, tableName, tableComment, mapper, generationDate);
                    }
                }
            }
        } catch (Exception e) {
            log.error("Critical error during record generation", e);
            throw new MojoExecutionException("Generation failed", e);
        }
    }

    /**
     * Template model of a single record component (a database column or an {@code extraFields} entry).
     * Handlebars resolves the record accessors by name, exactly like the keys of a map.
     *
     * @param javaName         Java component name
     * @param dbName           database column name (empty for extra fields)
     * @param dbColComment     description already escaped for a Java string literal (may be empty)
     * @param notNull          whether the column is declared NOT NULL
     * @param annotations      custom annotations, emitted verbatim
     * @param stringSize       max size for {@code @Size}, or 0 when not applicable
     * @param type             simple (or generic) Java type
     * @param hasCustomMapping whether {@code @Column} must be emitted
     */
    public record FieldModel(String javaName, String dbName, String dbColComment, boolean notNull,
                             List<String> annotations, int stringSize, String type, boolean hasCustomMapping) {

        static FieldModel extra(String javaName, ColumnConfig conf) {
            return new FieldModel(javaName, "", toSchemaDescription(conf.getDescription()), false,
                    conf.getAnnotations(), 0, conf.getType(), false);
        }
    }

    /**
     * Generates a Java record file based on the metadata and configuration of a database table.
     * The generated file will be created in the specified output directory and rendered using
     * a predefined Handlebars template.
     *
     * @param meta The metadata object used to query database schema information.
     * @param tableName The name of the database table for which the record file is generated.
     * @param tableComment The description or comment associated with the database table.
     * @param mapper The type mapper used to map database types to Java types.
     * @param generationDate The generation timestamp shared by all records of this execution.
     * @throws Exception If an error occurs while generating the record file, querying the database,
     *                   or writing the output file.
     */
    private void generateRecordFile(DatabaseMetaData meta, String tableName, String tableComment,
                                    AbstractTypeMapper mapper, String generationDate) throws Exception {
        TableConfig tableConf = mappings.getTableConfig(tableName);
        String javaClassName = tableConf.getName();
        String catalog = mapper.getCatalog();
        String schema = mapper.getSchemaPattern();

        log.info("Generating: {} -> {}", tableName, javaClassName);

        List<FieldModel> pkCols = new ArrayList<>();
        List<FieldModel> cols = new ArrayList<>();
        Set<String> pkNames = new HashSet<>();
        Set<String> imports = new TreeSet<>();

        // Table-level imports first, so they take precedence over importRegistry entries
        tableConf.getImports().forEach(imp -> addToImports(imp, imports));

        // Collect primary key column names (normalized for case-insensitive lookup)
        try (ResultSet rs = meta.getPrimaryKeys(catalog, schema, tableName)) {
            while (rs.next()) pkNames.add(rs.getString("COLUMN_NAME").toLowerCase(Locale.ROOT));
        }

        // Reverse-engineer columns from JDBC metadata and apply per-column mappings
        try (ResultSet rs = meta.getColumns(catalog, schema, tableName, null)) {
            while (rs.next()) {
                String dbColName = rs.getString("COLUMN_NAME");
                int dataType = rs.getInt("DATA_TYPE");
                String typeName = rs.getString("TYPE_NAME");
                int precision = rs.getInt("COLUMN_SIZE");
                int scale = rs.getInt("DECIMAL_DIGITS");
                boolean notNull = DatabaseMetaData.columnNoNulls == rs.getInt("NULLABLE");
                String remarks = rs.getString("REMARKS");

                ColumnConfig colConf = tableConf.getColumnConfig(dbColName);
                String type = colConf.getType() != null ? colConf.getType()
                        : resolveMappedType(mapper.mapSqlType(dataType, typeName, precision, scale), imports);
                addRegistryImports(colConf, imports);

                String description = colConf.getDescription() != null ? colConf.getDescription() : remarks;
                int stringSize = ("String".equals(type) && precision < MAX_VALIDATED_SIZE) ? precision : 0;

                FieldModel field = new FieldModel(colConf.getName(), dbColName, toSchemaDescription(description),
                        notNull, colConf.getAnnotations(), stringSize, type, colConf.isCustomName());
                (pkNames.contains(dbColName.toLowerCase(Locale.ROOT)) ? pkCols : cols).add(field);
            }
        }

        // Append configured extraFields and verify all record component names are unique
        tableConf.getExtraFields().forEach((fieldName, conf) -> {
            addRegistryImports(conf, imports);
            cols.add(FieldModel.extra(fieldName, conf));
        });
        checkUniqueComponentNames(tableName, pkCols, cols);

        // Resolve and validate the target Java package
        String subPackage = tableConf.getSubPackage();
        String fullPackageName = (subPackage == null || subPackage.isBlank()) ? packageName : packageName + "." + subPackage;

        if (!SourceVersion.isName(fullPackageName) || !fullPackageName.equals(fullPackageName.toLowerCase(Locale.ROOT))) {
            log.error("Invalid package name: {}", fullPackageName);
            throw new MojoExecutionException("Invalid package name: " + fullPackageName);
        }

        // Derive template flags in a single pass to emit only needed imports and annotations
        boolean remarksAvailable = !tableComment.isEmpty();
        boolean validationsAvailable = false;
        boolean hasCustomFieldMappings = false;
        for (List<FieldModel> group : List.of(pkCols, cols)) {
            for (FieldModel f : group) {
                if (!f.dbColComment().isEmpty()) remarksAvailable = true;
                if (f.notNull() || f.stringSize() > 0) validationsAvailable = true;
                if (f.hasCustomMapping()) hasCustomFieldMappings = true;
            }
        }

        // Render Handlebars template and write the generated Java record
        Map<String, Object> context = Map.ofEntries(
                entry("generationDate", generationDate),
                entry("packageName", fullPackageName),
                entry("className", javaClassName),
                entry("dbTableName", tableName),
                entry("dbTableComment", tableComment),
                entry("dbTableSchemaComment", escapeJavaString(tableComment)),
                entry("hasCustomTableMapping", forceTableAnnotation || tableConf.isCustomName()),
                entry("hasCustomFieldMappings", hasCustomFieldMappings),
                entry("remarksAvailable", useSwagger && remarksAvailable),
                entry("validationAvailable", useJakartaValidation && validationsAvailable),
                entry("pkColumns", pkCols),
                entry("columns", cols),
                entry("hasCompositePk", pkCols.size() > 1),
                entry("imports", imports)
        );

        Path outDir = outputPath.resolve(fullPackageName.replace(".", "/"));
        Files.createDirectories(outDir);
        Files.writeString(outDir.resolve(javaClassName + ".java"), template.apply(context));
    }

    /**
     * Ensures that the components of the generated record have unique names: the primary key
     * (a single column, or {@code id} for a composite key), the columns and the extra fields.
     */
    private static void checkUniqueComponentNames(String tableName, List<FieldModel> pkCols, List<FieldModel> cols)
            throws MojoExecutionException {
        Set<String> names = new HashSet<>();
        if (pkCols.size() > 1) names.add("id");
        else pkCols.forEach(pk -> names.add(pk.javaName()));

        for (FieldModel field : cols) {
            if (!names.add(field.javaName()))
                throw new MojoExecutionException("Duplicate field name '%s' in table '%s'".formatted(field.javaName(), tableName));
        }
    }

    /**
     * Adds the {@code importRegistry} classes referenced by the custom type and by the annotations of a field.
     */
    private void addRegistryImports(ColumnConfig conf, Set<String> imports) {
        addRegistryImports(conf.getType(), imports);
        conf.getAnnotations().forEach(annotation -> addRegistryImports(annotation, imports));
    }

    /**
     * Adds {@code importRegistry} classes referenced by a field type or annotation.
     * Any import already present with the same simple name wins; a warning is logged when they differ.
     */
    private void addRegistryImports(String expression, Set<String> imports) {
        for (String fqcn : mappings.findRegistryImports(expression)) {
            String suffix = "." + fqcn.substring(fqcn.lastIndexOf('.') + 1);
            String existing = imports.stream().filter(imp -> imp.endsWith(suffix)).findFirst().orElse(null);
            if (existing == null) imports.add(fqcn);
            else if (!existing.equals(fqcn))
                log.warn("importRegistry entry {} skipped: {} is already imported with the same simple name", fqcn, existing);
        }
    }

    /**
     * Extracts all qualified class names from a mapped SQL type (including generic arguments such as
     * {@code java.util.List<java.util.UUID>}), adds them to imports, and returns the simplified Java type.
     */
    private static String resolveMappedType(String mappedType, Set<String> imports) {
        Matcher matcher = QUALIFIED_TYPE_PATTERN.matcher(mappedType);
        StringBuilder simplified = new StringBuilder(mappedType.length());
        while (matcher.find()) {
            String fqcn = matcher.group();
            addToImports(fqcn, imports);
            matcher.appendReplacement(simplified, Matcher.quoteReplacement(fqcn.substring(fqcn.lastIndexOf('.') + 1)));
        }
        matcher.appendTail(simplified);
        return simplified.toString();
    }

    /**
     * Adds a fully qualified class name to the imports, unless it is not qualified or belongs to {@code java.lang}
     * (sub-packages such as {@code java.lang.reflect} are still imported).
     */
    private static void addToImports(String fqcn, Set<String> imports) {
        if (fqcn == null || fqcn.isBlank()) return;
        String name = fqcn.trim();
        boolean javaLang = name.startsWith(CORE_PACKAGE_PREFIX) && name.indexOf('.', CORE_PACKAGE_PREFIX.length()) < 0;
        if (name.indexOf('.') > 0 && !javaLang) imports.add(name);
    }

    /**
     * Loads the generator mappings from a YAML file.
     * @param path Path to the mappings file.
     * @return GeneratorMappings instance.
     * @throws MojoExecutionException If the file doesn't exist or parsing fails.
     */
    private GeneratorMappings loadMappings(Path path) throws MojoExecutionException {
        if (path == null) {
            log.info("No mappings file specified. Falling back to default values.");
            return new GeneratorMappings();
        }
        else {
            if (!Files.exists(path)) throw new MojoExecutionException("Mappings path not exists: " + path);
            log.info("Using mappings file: {}", path);
            try (InputStream is = Files.newInputStream(path)) {
                Yaml yaml = new Yaml(new Constructor(GeneratorMappings.class, new LoaderOptions()));
                GeneratorMappings loaded = yaml.load(is);
                return loaded != null ? loaded : new GeneratorMappings();
            } catch (Exception e) {
                throw new MojoExecutionException("Failed while parsing mappings file: ", e);
            }
        }
    }

    /**
     * Loads the Handlebars template (supports conditional helpers).
     * @param path Optional path to a folder containing custom templates.
     * @return Compiled Handlebars Template.
     * @throws MojoExecutionException If the template cannot be loaded or compiled.
     */
    private Template loadTemplate(Path path) throws MojoExecutionException {
        TemplateLoader loader;

        if (path != null) {
            if (!Files.exists(path)) throw new MojoExecutionException("Templates path not exists: " + path);
            else loader = new FileTemplateLoader(path.toFile(), HBS_EXTENSION);
            log.info("Using template file from folder: {}", path);
        }
        else {
            log.info("No custom templates path specified. Falling back to default values.");
            loader = new ClassPathTemplateLoader("/templates", HBS_EXTENSION);
        }

        try  {
            Handlebars handlebars = new Handlebars(loader);
            handlebars.registerHelpers(ConditionalHelpers.class);
            return handlebars.compile(TPL_TABLE_RECORD);
        } catch (Exception e) {
            throw new MojoExecutionException("Failed to parse record template: " + TPL_TABLE_RECORD, e);
        }
    }

    /**
     * Loads database configuration properties from a file.
     * @param path Path to the .env or properties file.
     * @return Loaded Properties.
     * @throws MojoExecutionException If the file cannot be read.
     */
    private Properties loadEnv(Path path) throws MojoExecutionException {
        Properties props = new Properties();
        try (InputStream is = Files.newInputStream(path)) {
            props.load(is);
            return props;
        } catch (IOException e) {
            throw new MojoExecutionException("Failed to load DB properties file: " + path, e);
        }
    }


    /**
     * Cleans up a database remark by normalizing its whitespace.
     * Consecutive whitespace characters are replaced with a single space,
     * and leading/trailing whitespace is removed.
     *
     * @param input The input string to be cleaned. If null or blank, an empty string is returned.
     * @return The cleaned and normalized string, or an empty string if the input is null or blank.
     */
    private static String cleanDBRemark(String input) {
        if (input == null || input.isBlank()) return "";

        return WHITESPACE_PATTERN.matcher(input).replaceAll(" ").trim();
    }

    /**
     * Normalizes a description and escapes it for a Java string literal ({@code @Schema(description = "...")}).
     */
    private static String toSchemaDescription(String input) {
        return escapeJavaString(cleanDBRemark(input));
    }

    private static String escapeJavaString(String input) {
        if (input == null || input.isEmpty()) return "";
        return input.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    // Setters

    public void setEnvPath(Path envPath) {
        this.envPath = envPath;
    }

    public void setMappingsPath(Path mappingsPath) {
        this.mappingsPath = mappingsPath;
    }

    public void setPackageName(String packageName) {
        this.packageName = packageName;
    }

    public void setOutputPath(Path outputPath) {
        this.outputPath = outputPath;
    }

    public void setUseOffsetDateTime(boolean useOffsetDateTime) {
        this.useOffsetDateTime = useOffsetDateTime;
    }

    public void setUseSwagger(boolean useSwagger) {
        this.useSwagger = useSwagger;
    }

    public void setUseJakartaValidation(boolean useJakartaValidation) {
        this.useJakartaValidation = useJakartaValidation;
    }

    public void setUseJackson3(boolean useJackson3) {
        this.useJackson3 = useJackson3;
    }

    public void setForceTableAnnotation(boolean forceTableAnnotation) {
        this.forceTableAnnotation = forceTableAnnotation;
    }

    public void setIncludeViews(boolean includeViews) {
        this.includeViews = includeViews;
    }

    public void setTemplatesPath(Path templatesPath) {
        this.templatesPath = templatesPath;
    }
}