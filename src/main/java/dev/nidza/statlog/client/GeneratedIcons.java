package dev.nidza.statlog.client;

import com.mojang.logging.LogUtils;
import com.mojang.blaze3d.platform.NativeImage;
import dev.nidza.statlog.config.AttributeDefinition;
import dev.nidza.statlog.config.AttributeTab;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public final class GeneratedIcons {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String[] DEFAULTS = {"attack_knockback", "attack_speed", "breath_control",
            "fall_resistance", "fire_resistance", "health", "jump_strength", "knockback_resistance",
            "luck", "mining_speed", "resistance", "speed", "step_height", "strength", "swimming"};
    private static final String[] DEFAULT_TABS = {"combat", "survival", "underwater", "utility"};
    private static final Map<ResourceLocation, Long> LOADED = new HashMap<>();
    private static Map<String, AttributeDefinition> previousDefinitions = Map.of();
    private static List<AttributeTab> previousTabs = List.of();
    private static Map<String, String> previousCurrencyTextures = Map.of();

    public static void resourceReload() {
        LOADED.clear();
        reload();
    }

    public static void reload() {
        Path root = FMLPaths.CONFIGDIR.get().resolve("statlog/icons");
        try {
            Map<String, String> currencyTextures = new HashMap<>();
            for (String id : ClientState.customPoints()) {
                currencyTextures.put(id + "/icon", ClientState.pointIcon(id));
                currencyTextures.put(id + "/orb", ClientState.pointOrbTexture(id));
            }
            boolean changed = !previousDefinitions.equals(ClientState.definitions())
                    || !previousTabs.equals(ClientState.tabs()) || !previousCurrencyTextures.equals(currencyTextures);
            if (changed) LOADED.clear();
            Files.createDirectories(root);
            Path metadata = root.resolve("pack.mcmeta");
            if (Files.notExists(metadata)) {
                seedDefaults(root);
                Files.writeString(metadata,
                        "{\"pack\":{\"pack_format\":34,\"description\":\"Statlog generated icons\"}}\n");
            }
            for (AttributeDefinition def : ClientState.definitions().values()) {
                Path base = path(def.icon());
                if (base == null) continue;
                ensure(base, "attributes", base.getFileName().toString(), false, changed);
                load(def.icon(), base);
                if (def.maxIcon()) {
                    String maxIcon = def.displayedIcon(def.maxLevel());
                    Path max = path(maxIcon);
                    if (max != null) {
                        if (Files.notExists(max) || changed) {
                            Files.createDirectories(max.getParent());
                            String placeholder = "/assets/statlog/icon_placeholders/attributes/" + max.getFileName();
                            if (def.maxIconSepia() && GeneratedIcons.class.getResource(placeholder) != null)
                                copyPlaceholder(max, placeholder, true);
                            else if (def.maxIconSepia()) sepia(base, max);
                            else Files.copy(base, max, StandardCopyOption.REPLACE_EXISTING);
                        }
                        load(maxIcon, max);
                    }
                }
            }
            List<AttributeTab> tabs = ClientState.tabs();
            for (int i = 0; i < tabs.size(); i++) {
                AttributeTab tab = tabs.get(i);
                Path file = path(tab.texture());
                if (file == null) continue;
                ensure(file, i < 6 ? "tab_bottom" : "tab_top", file.getFileName().toString(), true, changed);
                load(tab.texture(), file);
            }
            for (String id : ClientState.customPoints()) {
                String icon = ClientState.pointIcon(id);
                Path iconFile = path(icon);
                if (iconFile != null) {
                    ensure(iconFile, "currency", iconFile.getFileName().toString(), false, changed);
                    load(icon, iconFile);
                }
                String orb = ClientState.pointOrbTexture(id);
                Path orbFile = path(orb);
                if (orbFile != null) {
                    ensure(orbFile, "orb", orbFile.getFileName().toString(), false, changed);
                    load(orb, orbFile);
                }
            }
            previousDefinitions = ClientState.definitions();
            previousTabs = ClientState.tabs();
            previousCurrencyTextures = Map.copyOf(currencyTextures);
        } catch (IOException error) {
            LOGGER.error("Could not prepare Statlog icon files in {}", root, error);
        }
    }

    public static ResourceLocation texture(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null) return null;
        if (Minecraft.getInstance().getResourceManager().getResource(key).isPresent()) return key;
        ResourceLocation generated = generatedKey(key);
        return LOADED.containsKey(generated) ? generated : key;
    }

    private static Path path(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null || !key.getNamespace().equals("statlog")
                || !key.getPath().matches("textures/(gui/(attributes|tabs|currencies)|entity/currency_orbs)/[a-z0-9_.-]+\\.png")) return null;
        return FMLPaths.CONFIGDIR.get().resolve("statlog/icons/assets/statlog").resolve(key.getPath());
    }

    static void seedDefaults(Path root) throws IOException {
        for (String name : DEFAULTS) {
            for (String suffix : new String[]{".png", "_max.png"}) {
                String file = name + suffix;
                copyPlaceholder(root.resolve("assets/statlog/textures/gui/attributes/" + file),
                        "/assets/statlog/icon_placeholders/attributes/" + file, false);
            }
        }
        for (String name : DEFAULT_TABS) {
            String file = name + ".png";
            copyPlaceholder(root.resolve("assets/statlog/textures/gui/tabs/" + file),
                    "/assets/statlog/icon_placeholders/tabs/" + file, false);
        }
    }

    static void ensure(Path file, String placeholder, String name, boolean tab, boolean changed) throws IOException {
        String named = "/assets/statlog/icon_placeholders/" + (tab ? "tabs/" : "attributes/") + name;
        boolean hasNamedPlaceholder = !placeholder.equals("currency") && !placeholder.equals("orb")
                && GeneratedIcons.class.getResource(named) != null;
        if (Files.exists(file) && !(changed && hasNamedPlaceholder)) return;
        String resource = placeholder.equals("currency") || placeholder.equals("orb")
                ? "/assets/statlog/textures/gui/statlog_currency.png"
                : hasNamedPlaceholder ? named
                : tab ? "/assets/statlog/icon_placeholders/tabs/" + placeholder + ".png"
                : "/assets/statlog/icon_placeholders/attributes/"
                        + DEFAULTS[ThreadLocalRandom.current().nextInt(DEFAULTS.length)] + ".png";
        copyPlaceholder(file, resource, true);
    }

    private static void copyPlaceholder(Path file, String resource, boolean replace) throws IOException {
        if (!replace && Files.exists(file)) return;
        Files.createDirectories(file.getParent());
        try (InputStream in = GeneratedIcons.class.getResourceAsStream(resource)) {
            if (in == null) throw new IOException("Missing placeholder " + resource);
            Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void sepia(Path source, Path target) throws IOException {
        BufferedImage image = ImageIO.read(source.toFile());
        if (image == null) throw new IOException("Invalid PNG " + source);
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            int pixel = image.getRGB(x, y);
            int r = pixel >> 16 & 255, g = pixel >> 8 & 255, b = pixel & 255;
            int sr = Math.min(255, (393 * r + 769 * g + 189 * b) / 1000);
            int sg = Math.min(255, (349 * r + 686 * g + 168 * b) / 1000);
            int sb = Math.min(255, (272 * r + 534 * g + 131 * b) / 1000);
            image.setRGB(x, y, pixel & 0xFF000000 | sr << 16 | sg << 8 | sb);
        }
        ImageIO.write(image, "png", target.toFile());
    }

    private static void load(String id, Path file) throws IOException {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null) return;
        ResourceLocation generated = generatedKey(key);
        long modified = Files.getLastModifiedTime(file).toMillis();
        if (LOADED.getOrDefault(generated, -1L) == modified) return;
        try (InputStream in = Files.newInputStream(file)) {
            Minecraft.getInstance().getTextureManager().register(generated, new DynamicTexture(NativeImage.read(in)));
            LOADED.put(generated, modified);
        } catch (Exception error) {
            LOGGER.warn("Could not load Statlog icon {}", file, error);
        }
    }

    private static ResourceLocation generatedKey(ResourceLocation key) {
        return ResourceLocation.fromNamespaceAndPath("statlog", "generated/" + key.getPath());
    }

    private GeneratedIcons() {}
}
