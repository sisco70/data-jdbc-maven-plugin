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

import java.sql.Types;

public class MySqlTypeMapper extends AbstractTypeMapper {

    public MySqlTypeMapper(String timestampTzClassName, String jsonNodePackage, String catalog, String schemaPattern) {
        super(timestampTzClassName, jsonNodePackage, catalog, schemaPattern);
    }

    @Override
    public String mapSqlType(int type, String typeName, int precision, int scale) {
        String name = normalizeTypeName(typeName);

        return switch (type) {
            case Types.TINYINT -> (precision == 1 || name.contains("bool")) ? "java.lang.Boolean" : "java.lang.Integer";
            case Types.INTEGER -> name.contains("unsigned") ? "java.lang.Long" : "java.lang.Integer";
            case Types.BIGINT -> name.contains("unsigned") ? "java.math.BigInteger" : "java.lang.Long";
            case Types.FLOAT, Types.REAL -> "java.lang.Float";
            case Types.BIT -> precision > 1 ? "byte[]" : "java.lang.Boolean";
            case Types.CHAR, Types.LONGVARCHAR -> name.contains("json") ? jsonNodePackage : "java.lang.String";
            case Types.TIMESTAMP -> name.contains("timestamp") ? timestampTzClassName : "java.time.LocalDateTime";

            case Types.OTHER, Types.JAVA_OBJECT -> switch (name) {
                case "json" -> jsonNodePackage;
                case "year" -> "java.lang.Integer";
                case "geometry", "point", "linestring", "polygon",
                     "multipoint", "multilinestring", "multipolygon",
                     "geometrycollection" -> "byte[]";
                default -> name.contains("json") ? jsonNodePackage : "java.lang.String";
            };

            default -> mapCommonSqlType(type, name);
        };
    }

    @Override
    protected String mapFallbackSqlType(int type, String name) {
        if (name.contains("year")) return "java.lang.Integer";
        if (name.contains("enum") || name.contains("set")) return "java.lang.String";
        return super.mapFallbackSqlType(type, name);
    }
}