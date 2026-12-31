package com.webcrafters.confease_backend;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards how the database gets its schema and seed data.
 *
 * 01-cms_create.sql starts with DROP DATABASE, so it must run only when the
 * MySQL volume is first created (docker-entrypoint-initdb.d), never on every
 * backend start. Running it on each start wiped all data and dropped the
 * reviewer_application table.
 */
class DatabaseInitConfigTest {

    // Surefire runs tests from backend/
    private static final Path REPO_ROOT = Path.of("..").toAbsolutePath().normalize();
    private static final Path SQL_DIR = REPO_ROOT.resolve("backend/src/main/resources/sql");

    private Properties applicationProperties() throws IOException {
        Properties props = new Properties();
        try (InputStream in = getClass().getResourceAsStream("/application.properties")) {
            props.load(in);
        }
        return props;
    }

    private List<String> dockerCompose() throws IOException {
        return Files.readAllLines(REPO_ROOT.resolve("docker-compose.yml"));
    }

    @Test
    void backendStartupDoesNotRunTheSchemaScripts() throws IOException {
        assertThat(applicationProperties().getProperty("spring.sql.init.mode")).isEqualTo("never");
    }

    @Test
    void dockerComposeSeedsANewDatabaseFromTheSqlFolder() throws IOException {
        String mount = dockerCompose().stream()
                .filter(line -> line.contains(":/docker-entrypoint-initdb.d"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("db service has no docker-entrypoint-initdb.d mount"));
        String hostPath = mount.trim().replaceFirst("^-\\s*", "").split(":/docker-entrypoint-initdb.d")[0];

        Path mounted = REPO_ROOT.resolve(hostPath).normalize();
        assertThat(mounted).isEqualTo(SQL_DIR);
        assertThat(mounted.resolve("01-cms_create.sql")).exists();
        assertThat(mounted.resolve("05-reviewer_applications.sql")).exists();
    }

    // During first-time setup MySQL runs a temporary server with networking off.
    // A socket ping ("-h localhost") already succeeds then; a TCP ping does not,
    // so the backend only starts once the seed scripts have finished.
    @Test
    void databaseHealthcheckPingsOverTcp() throws IOException {
        String healthcheck = dockerCompose().stream()
                .filter(line -> line.contains("mysqladmin") && line.contains("ping"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("db service has no mysqladmin ping healthcheck"));
        assertThat(healthcheck).contains("127.0.0.1").doesNotContain("\"localhost\"");
    }

    // Opt-in reset (SPRING_SQL_INIT_MODE=always) must rebuild every table, including reviewer_application
    @Test
    void optInResetScriptListIncludesTheReviewerApplicationTable() throws IOException {
        String locations = applicationProperties().getProperty("spring.sql.init.data-locations");
        assertThat(locations).contains("classpath:sql/05-reviewer_applications.sql");
    }
}
