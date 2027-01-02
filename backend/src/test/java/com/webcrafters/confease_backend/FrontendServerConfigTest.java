package com.webcrafters.confease_backend;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * nginx serves the frontend image. On its default site the JavaScript went out uncompressed
 * (about 1.6 s more on a phone, per Lighthouse) and reloading an app page such as /conference
 * gave nginx's 404 instead of the app.
 */
class FrontendServerConfigTest {

    // Surefire runs tests from backend/
    private static final Path REPO_ROOT = Path.of("..").toAbsolutePath().normalize();

    private static String read(String file) throws IOException {
        return Files.readString(REPO_ROOT.resolve(file));
    }

    @Test
    void theFrontendImageServesTheAppsOwnNginxSite() throws IOException {
        assertThat(read("frontend/Dockerfile"))
                .containsPattern("(?m)^COPY nginx\\.conf /etc/nginx/conf\\.d/default\\.conf\\s*$");
    }

    @Test
    void textFilesAreSentCompressed() throws IOException {
        String conf = read("frontend/nginx.conf");
        assertThat(conf).containsPattern("(?m)^\\s*gzip on;");

        Matcher types = Pattern.compile("gzip_types([^;]+);").matcher(conf);
        assertThat(types.find()).isTrue();
        assertThat(types.group(1).trim().split("\\s+"))
                .contains("application/javascript", "text/javascript", "text/css", "application/json", "image/svg+xml");
    }

    @Test
    void appPagesFallBackToIndexHtmlForAngularsRouter() throws IOException {
        assertThat(read("frontend/nginx.conf")).containsPattern("try_files \\$uri \\$uri/ /index\\.html;");
    }
}
