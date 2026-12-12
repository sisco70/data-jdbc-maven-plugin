package net.guarnie.maven.plugin.data.jdbc.mysql;

import org.flywaydb.core.Flyway;
import org.testcontainers.containers.JdbcDatabaseContainer;
import org.testcontainers.mysql.MySQLContainer;

/**
 * MySQL server shared by all MySQL integration tests ("singleton container").
 * Starts on first use and is stopped by Testcontainers (Ryuk) when the JVM exits.
 */
public final class MySqlTestServer {
    private static final String MIGRATIONS_LOCATION = "classpath:db/migration/mysql";

    private static final MySQLContainer CONTAINER = new MySQLContainer("mysql:8.4")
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

    private MySqlTestServer() {}

    public static JdbcDatabaseContainer<?> container() {
        return CONTAINER;
    }
}
