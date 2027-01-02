package com.webcrafters.confease_backend;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** The browser tab showed the Angular logo, the icon every new Angular project starts with. */
class FrontendIconTest {

    // Surefire runs tests from backend/
    private static final Path FAVICON = Path.of("../frontend/public/favicon.ico").toAbsolutePath().normalize();

    // SHA-256 of the favicon.ico that `ng new` creates
    private static final String ANGULAR_STOCK_ICON = "f9102be80297c0529207607be5277b4f90bca89d65988fa1771b91c7894e815f";

    @Test
    void theTabIconIsNotAngularsStockIcon() throws IOException, NoSuchAlgorithmException {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(FAVICON));
        assertThat(HexFormat.of().formatHex(hash)).isNotEqualTo(ANGULAR_STOCK_ICON);
    }

    // 16 px for the tab, 32 px for high-density screens and the taskbar, 48 px for Windows shortcuts
    @Test
    void theTabIconHasTheSizesBrowsersAskFor() throws IOException {
        ByteBuffer ico = ByteBuffer.wrap(Files.readAllBytes(FAVICON)).order(ByteOrder.LITTLE_ENDIAN);
        assertThat(ico.getShort(0)).isZero();
        assertThat(ico.getShort(2)).isEqualTo((short) 1); // an icon, not a cursor

        Set<Integer> sizes = new HashSet<>();
        for (int i = 0; i < ico.getShort(4); i++) {
            int width = Byte.toUnsignedInt(ico.get(6 + 16 * i));
            sizes.add(width == 0 ? 256 : width);
        }
        assertThat(sizes).contains(16, 32, 48);
    }
}
