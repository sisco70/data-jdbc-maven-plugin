package net.guarnie.maven.plugin.data.jdbc.sqlserver;

import org.flywaydb.core.Flyway;
import org.testcontainers.containers.JdbcDatabaseContainer;
import org.testcontainers.mssqlserver.MSSQLServerContainer;

/**
 * SQL Server container shared by all SQL Server integration tests ("singleton container").
 * Uses the official cross-platform SQL Server 2022 image in Express edition to minimize memory usage.
 */
public final class SqlServerTestServer {
    private static final String MIGRATIONS_LOCATION = "classpath:db/migration/sqlserver";
    public static final String SCHEMA = "app";

    private static final MSSQLServerContainer CONTAINER = new MSSQLServerContainer("mcr.microsoft.com/mssql/server:2022-latest")
            .acceptLicense()
            .withEnv("MSSQL_PID", "Express");

    static {
        CONTAINER.start();
        Flyway.configure()
                .dataSource(CONTAINER.getJdbcUrl(), CONTAINER.getUsername(), CONTAINER.getPassword())
                .schemas(SCHEMA)
                .createSchemas(true)
                .locations(MIGRATIONS_LOCATION)
                .load()
                .migrate();
    }

    private SqlServerTestServer() {}

    public static JdbcDatabaseContainer<?> container() {
        return CONTAINER;
    }
}
