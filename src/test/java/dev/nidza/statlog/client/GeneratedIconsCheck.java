package dev.nidza.statlog.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;

public final class GeneratedIconsCheck {
    public static void main(String[] args) throws Exception {
        Path parent = Path.of("build/tmp").toAbsolutePath();
        Files.createDirectories(parent);
        Path root = Files.createTempDirectory(parent, "statlog-icons-");
        try {
            GeneratedIcons.seedDefaults(root);
            Path attributes = root.resolve("assets/statlog/textures/gui/attributes");
            Path attackKnockback = attributes.resolve("attack_knockback.png");
            byte[] bundled = resource("/assets/statlog/icon_placeholders/attributes/attack_knockback.png");
            if (!Arrays.equals(Files.readAllBytes(attackKnockback), bundled)
                    || !Arrays.equals(Files.readAllBytes(attributes.resolve("attack_knockback_max.png")),
                    resource("/assets/statlog/icon_placeholders/attributes/attack_knockback_max.png"))
                    || !Arrays.equals(Files.readAllBytes(root.resolve("assets/statlog/textures/gui/tabs/underwater.png")),
                    resource("/assets/statlog/icon_placeholders/tabs/underwater.png")))
                throw new AssertionError("Bundled icon defaults were not seeded");

            byte[] custom = {1, 2, 3};
            Files.write(attackKnockback, custom);
            GeneratedIcons.ensure(attackKnockback, "attributes", "attack_knockback.png", false, false);
            if (!Arrays.equals(Files.readAllBytes(attackKnockback), custom))
                throw new AssertionError("Unchanged config replaced an edited icon");
            GeneratedIcons.ensure(attackKnockback, "attributes", "attack_knockback.png", false, true);
            if (!Arrays.equals(Files.readAllBytes(attackKnockback), bundled))
                throw new AssertionError("Config change did not refresh the default icon");

            Path underwater = root.resolve("assets/statlog/textures/gui/tabs/underwater.png");
            Files.write(underwater, custom);
            GeneratedIcons.ensure(underwater, "tab_bottom", "underwater.png", true, true);
            if (!Arrays.equals(Files.readAllBytes(underwater),
                    resource("/assets/statlog/icon_placeholders/tabs/underwater.png")))
                throw new AssertionError("Config change did not refresh the default tab");

            Path customName = attributes.resolve("custom_stat.png");
            GeneratedIcons.ensure(customName, "attributes", "custom_stat.png", false, true);
            Files.write(customName, custom);
            GeneratedIcons.ensure(customName, "attributes", "custom_stat.png", false, true);
            if (!Arrays.equals(Files.readAllBytes(customName), custom))
                throw new AssertionError("Config change replaced a custom icon");
        } finally {
            try (var files = Files.walk(root)) {
                files.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try { Files.deleteIfExists(path); }
                    catch (IOException error) { throw new UncheckedIOException(error); }
                });
            }
        }
    }

    private static byte[] resource(String name) throws IOException {
        try (InputStream input = GeneratedIconsCheck.class.getResourceAsStream(name)) {
            if (input == null) throw new IOException("Missing bundled icon " + name);
            return input.readAllBytes();
        }
    }
}
