package net.guarnie.maven.plugin.data.jdbc.oracle;

import org.flywaydb.core.Flyway;
import org.testcontainers.containers.JdbcDatabaseContainer;
import org.testcontainers.oracle.OracleContainer;

/**
 * Oracle Free server shared by all Oracle integration tests ("singleton container").
 * Uses the multi-arch {@code slim-faststart} image (native ARM64 and x86_64) migrated with
 * Oracle 19c-compatible DDL.
 */
public final class OracleTestServer {
    private static final String MIGRATIONS_LOCATION = "classpath:db/migration/oracle";

    private static final OracleContainer CONTAINER = new OracleContainer("gvenzl/oracle-free:23-slim-faststart")
            .withUsername("test")
            .withPassword("secret");

    static {
        CONTAINER.start();
        Flyway.configure()
                .dataSource(CONTAINER.getJdbcUrl(), CONTAINER.getUsername(), CONTAINER.getPassword())
                .locations(MIGRATIONS_LOCATION)
                .load()
                .migrate();
    }

    private OracleTestServer() {}

    public static JdbcDatabaseContainer<?> container() {
        return CONTAINER;
    }
}
