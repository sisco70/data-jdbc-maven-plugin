# CHANGELOG

### 1.0.1
- Updated runtime dependency: `handlebars` 4.6.1 (Java 17 compatible).
- Updated build and integration test tooling: `maven-failsafe-plugin` 3.7.0, `maven-source-plugin` 3.5.0, `flyway` 13.15.0, `mysql-connector-j` 26.10.0, `spring-boot-starter-data-jdbc` 4.2.1, `jackson-databind` 3.3.1.

### 1.0.0
- Added `includeViews` parameter (default `false`) to optionally generate Java records for database views in addition to tables.
- Added support for `extraFields` per table in `mappings.yml` to append custom Java fields (`type`, optional `annotations` and `description`) to generated records beyond reverse-engineered columns, with full `importRegistry` resolution. Names and `type` are validated while `mappings.yml` is loaded; duplicate component names (columns, primary key, extra fields) make the build fail.
- Added optional `description` override to `columns`; a blank column `type` now falls back to the type mapped from the database.
- Fixed `table-record.hbs` when `useSwagger` is `false` or when a table has no comment while columns do (avoids emitting unimported or empty `@Schema` annotations), and properly escaped Java string literals in `@Schema` descriptions.
- Fixed parameterized SQL type import resolution (e.g., PostgreSQL `_uuid` arrays mapped to `List<UUID>`), MySQL native `JSON` column mapping to `JsonNode` (reported as `CHAR`/`LONGVARCHAR` by MySQL Connector/J), and Oracle `TIMESTAMP WITH [LOCAL] TIME ZONE` mapping (vendor JDBC codes `-101`/`-102`).
- Added MariaDB 11.4, MySQL 8.4, Oracle Free 23 (19c-compatible DDL), and SQL Server 2022 Express integration tests (`testcontainers-mariadb`, `testcontainers-mysql`, `testcontainers-oracle-free`, `testcontainers-mssqlserver`, `mariadb-java-client` 4.0.0, `mysql-connector-j` 9.6.0, `ojdbc17` 23.26.4.0.0, `mssql-jdbc` 13.6.3.jre11, `flyway-mysql` / `flyway-database-oracle` / `flyway-sqlserver` 13.13.0) under `-Pintegration`.
- Hardened YAML deserialization and `.env` loading against `null` values/empty sections, deduplicated SQL type mappers with `Locale.ROOT` normalization, and cleaned up internal helpers and documentation.
- Cleaned up pom.xml (removed unused `maven-core` dependency, relaxed `requiredMavenVersion` to 3.9.0, fixed `maven-javadoc-plugin` configuration) and updated integration test tooling (Java 17 compatible): `build-helper-maven-plugin` 3.9.0, `postgresql` 42.7.15, `spring-boot-starter-data-jdbc` 4.2.0, `swagger-annotations` 3.0.0.

### 0.3.0
- Added the global `importRegistry` list to mappings.yml: fully qualified classes (enums, annotations...) declared once and imported only
  in the records that reference them by simple name in a column `type` or in an annotation. Table-level `imports` still work and take precedence
  on a clash of simple names.
- Integration tests moved to `src/it` and run only with the `integration` profile (`mvn -Pintegration verify`), which now holds all
  the test dependencies; they share a single PostgreSQL container.
- Fixed the default template table-record.hbs: annotations are no longer HTML-escaped (e.g. `@Marker(note = "x")` was generated with `&#x3D;` and `&quot;`).
- Updated: handlebars version 4.5.8
- Updated build and test tooling: maven-plugin-tools 3.16.0, maven-compiler-plugin 3.16.0, maven-failsafe-plugin 3.6.1, build-helper-maven-plugin 3.7.0 (requires Maven 3.9+ to run the integration tests),
  flyway 13.13.0, postgresql driver 42.7.14, swagger-annotations 2.2.56, jackson-databind 3.3.0

### 0.2.1
- Added a new parameter `forceTableAnnotation`, which specifies whether to force the use of the @Table annotation even in the absence of a specific named mapping (default=false).

### 0.2.0
- Fixed `useJakartaValidation` flag behavior, which now disables the use of Jakarta Validation annotations.
- Revision of SQL-to-Java type mapping logic. Now more accurate and specialized per database:
  - Added support for Array data types in PostgreSQL and Oracle (basic)
  - Added support for Geospatial data types in PostgreSQL and MySQL/MariaDB
- Java type customization: Overrides the internal engine's Java type for an attribute (e.g., to map a custom Enum)
- Added a preliminary version of integration tests
- Updated: handlebars version 4.5.4
- Updated: snakeyaml version 2.7

### 0.1.2
- Minor fixes in default template table-record.hbs (table comment in record main javadoc)
- Updated: handlebars version 4.5.3,  maven-plugin-api version 3.9.16

### 0.1.1
- Added the ability to specify a subPackage for individual records, which appends to the main packageName configured in the Maven pom.xml.

### 0.1.0
- Changed mappings.yml to use the new naming convention.
  See example inside README.md
- Added support to custom annotations and imports
- Added support to Jackson 3.x

### 0.0.6
- minor fixes
- Don't use the @Size annotation when the size of a text field exceeds 32768 characters

### 0.0.5
- new pom.xml configuration `useSwagger`: Include swagger annotations that use field and table descriptions (default):
- new pom.xml configuration `useJakartaValidation`: Includes Jakarta Validation annotations that refer to fields and tables (default):
- updated dependencies versions

### 0.0.4
- ⚠️ License Change: Starting from version 0.0.4, this project is licensed under the Apache License 2.0.

### 0.0.3
- First release
