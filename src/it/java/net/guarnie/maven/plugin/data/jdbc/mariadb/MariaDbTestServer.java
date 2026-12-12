package net.guarnie.maven.plugin.data.jdbc.mariadb;

import org.flywaydb.core.Flyway;
import org.testcontainers.containers.JdbcDatabaseContainer;
import org.testcontainers.mariadb.MariaDBContainer;

/**
 * MariaDB server shared by all MariaDB integration tests ("singleton container").
 * Starts on first use and is stopped by Testcontainers (Ryuk) when the JVM exits.
 */
public final class MariaDbTestServer {
    private static final String MIGRATIONS_LOCATION = "classpath:db/migration/mysql";

    private static final MariaDBContainer CONTAINER = new MariaDBContainer("mariadb:11.4")
            .withDatabaseName("test_db")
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

    private MariaDbTestServer() {}

    public static JdbcDatabaseContainer<?> container() {
        return CONTAINER;
    }
}
