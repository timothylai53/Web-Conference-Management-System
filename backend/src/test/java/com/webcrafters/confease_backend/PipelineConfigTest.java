package com.webcrafters.confease_backend;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Jenkins push stage tags the images that docker compose built. If the names in the
 * Jenkinsfile and docker-compose.yml drift apart, "docker tag" finds no image and the push fails.
 */
class PipelineConfigTest {

    // Surefire runs tests from backend/
    private static final Path REPO_ROOT = Path.of("..").toAbsolutePath().normalize();

    private static String read(String file) throws IOException {
        return Files.readString(REPO_ROOT.resolve(file));
    }

    private static Set<String> all(Pattern pattern, String text) {
        Set<String> found = new LinkedHashSet<>();
        Matcher m = pattern.matcher(text);
        while (m.find()) {
            found.add(m.group(1));
        }
        return found;
    }

    @Test
    void jenkinsTagsTheImagesThatComposeBuilds() throws IOException {
        Set<String> composeImages = all(Pattern.compile("(?m)^\\s+image:\\s*(\\S+confease-\\S+)\\s*$"), read("docker-compose.yml"));
        Set<String> jenkinsImages = all(Pattern.compile("(?m)^\\s*(?:BACKEND|FRONTEND)_IMAGE\\s*=\\s*'([^']+)'"), read("Jenkinsfile"));

        assertThat(composeImages).hasSize(2);
        assertThat(jenkinsImages).containsExactlyInAnyOrderElementsOf(composeImages);
    }
}
