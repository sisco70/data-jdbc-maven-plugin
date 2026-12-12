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
package net.guarnie.maven.plugin.data.jdbc.types;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Types;
import java.util.Locale;

public abstract class AbstractTypeMapper {

    protected final Logger log = LoggerFactory.getLogger(getClass());

    protected final String timestampTzClassName;
    protected final String jsonNodePackage;
    protected final String catalog;
    protected final String schemaPattern;

    public AbstractTypeMapper(String timestampTzClassName, String jsonNodePackage, String catalog, String schemaPattern) {
        this.timestampTzClassName = timestampTzClassName;
        this.jsonNodePackage = jsonNodePackage;
        this.catalog = catalog;
        this.schemaPattern = schemaPattern;
    }

    public String getSchemaPattern() {
        return schemaPattern;
    }

    public String getCatalog() { return catalog; }

    public abstract String mapSqlType(int type, String typeName, int precision, int scale);

    protected static String normalizeTypeName(String typeName) {
        return typeName == null ? "" : typeName.toLowerCase(Locale.ROOT);
    }

    protected String mapCommonSqlType(int type, String name) {
        return switch (type) {
            case Types.INTEGER, Types.SMALLINT, Types.TINYINT -> "java.lang.Integer";
            case Types.BIGINT -> "java.lang.Long";
            case Types.DECIMAL, Types.NUMERIC -> "java.math.BigDecimal";
            case Types.FLOAT, Types.REAL, Types.DOUBLE -> "java.lang.Double";
            case Types.VARCHAR, Types.CHAR, Types.LONGVARCHAR, Types.CLOB,
                 Types.NVARCHAR, Types.NCHAR, Types.NCLOB -> "java.lang.String";
            case Types.BOOLEAN, Types.BIT -> "java.lang.Boolean";
            case Types.TIMESTAMP -> "java.time.LocalDateTime";
            case Types.DATE -> "java.time.LocalDate";
            case Types.TIME -> "java.time.LocalTime";
            case Types.BINARY, Types.VARBINARY, Types.LONGVARBINARY, Types.BLOB -> "byte[]";
            default -> mapFallbackSqlType(type, name);
        };
    }

    protected String mapFallbackSqlType(int type, String name) {
        if (name.contains("json")) return jsonNodePackage;
        log.warn("Unsupported SQL type: {} (name: {}), falling back to Object", type, name);
        return "java.lang.Object";
    }
}