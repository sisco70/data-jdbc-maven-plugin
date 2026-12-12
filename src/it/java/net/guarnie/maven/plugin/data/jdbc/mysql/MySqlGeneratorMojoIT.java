package net.guarnie.maven.plugin.data.jdbc.mysql;

import org.testcontainers.containers.JdbcDatabaseContainer;

/**
 * Runs the MySQL-family integration test suite against a real MySQL 8.4 container using MySQL Connector/J.
 */
class MySqlGeneratorMojoIT extends AbstractMySqlFamilyIntegrationTest {

    @Override
    protected JdbcDatabaseContainer<?> getContainer() {
        return MySqlTestServer.container();
    }

    @Override
    protected boolean expectsNativeJsonNode() {
        return true;
    }
}
