package net.guarnie.maven.plugin.data.jdbc.mariadb;

import net.guarnie.maven.plugin.data.jdbc.mysql.AbstractMySqlFamilyIntegrationTest;
import org.testcontainers.containers.JdbcDatabaseContainer;

/**
 * Runs the MySQL-family integration test suite against a real MariaDB 11.4 container using MariaDB Connector/J.
 */
class MariaDbGeneratorMojoIT extends AbstractMySqlFamilyIntegrationTest {

    @Override
    protected JdbcDatabaseContainer<?> getContainer() {
        return MariaDbTestServer.container();
    }
}
