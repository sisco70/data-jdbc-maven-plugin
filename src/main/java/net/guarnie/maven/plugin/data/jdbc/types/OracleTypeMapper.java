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

public class OracleTypeMapper extends AbstractTypeMapper {

    public OracleTypeMapper(String timestampTzClassName, String jsonNodePackage, String catalog, String schemaPattern) {
        super(timestampTzClassName, jsonNodePackage, catalog, schemaPattern);
    }

    @Override
    public String mapSqlType(int type, String typeName, int precision, int scale) {
        String name = normalizeTypeName(typeName);

        return switch (type) {
            case Types.DECIMAL, Types.NUMERIC ->
                    (scale > 0 || scale == -127 || precision <= 0 || precision > 18)
                            ? "java.math.BigDecimal" : (precision < 10 ? "java.lang.Integer" : "java.lang.Long");
            case -101, -102, Types.TIMESTAMP_WITH_TIMEZONE -> timestampTzClassName;
            case Types.TIMESTAMP -> (name.contains("time zone") || name.contains("timezone")) ? timestampTzClassName : "java.time.LocalDateTime";
            case Types.ROWID -> "java.lang.String";
            case Types.ARRAY -> "java.util.List<Object>";
            case Types.OTHER, Types.STRUCT -> name.contains("json") ? jsonNodePackage : "java.lang.String";
            default -> mapCommonSqlType(type, name);
        };
    }
}