package dev.nidza.statlog.config;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class AttributeConfigCheck {
    public static void main(String[] args) throws Exception {
        Path file = Path.of("build/tmp/attribute-config-check.toml");
        Files.createDirectories(file.getParent());
        try (InputStream template = AttributeConfigCheck.class.getResourceAsStream("/default-statlog-attributes.toml")) {
            if (template == null) throw new AssertionError("Missing default config template");
            Files.copy(template, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        AttributeDefinitions.load(file);
        UnmodifiableConfig defaults = new TomlParser().parse(Files.readString(file));
        if (AttributeDefinitions.all().size() != count(defaults.get("listed_attributes"))
                || AttributeDefinitions.tabs().size() != count(defaults.get("attribute_tabs"))
                || AttributeDefinitions.customPoints().size() != count(defaults.get("custom_points")))
            throw new AssertionError("Bundled config contains entries that did not load");

        Files.writeString(file, """
                custom_points = ["POWER"]
                [point_orb_textures]
                POWER = "power.png"
                [[listed_attributes]]
                attribute = "minecraft:generic.attack_damage"
                key = "strength"
                currency = "POWER"
                """);
        AttributeDefinitions.load(file);
        CurrencyDefinition power = AttributeDefinitions.currencies().get("POWER");
        if (power == null || !power.orbTexture().equals("statlog:textures/entity/currency_orbs/power.png")
                || !AttributeDefinitions.resolve("strength").acceptedPoints().equals(java.util.List.of("POWER")))
            throw new AssertionError("Custom currency or orb texture did not load correctly");

        Files.writeString(file, """
                custom_points = []
                [[attribute_tabs]]
                id = "combat"
                name = "Combat"
                item = "minecraft:iron_sword"
                texture = "combat.png"
                visible = false
                [[listed_attributes]]
                attribute = "minecraft:generic.attack_damage"
                name = "Strength"
                currency = "XP"
                icon = "statlog:textures/gui/attributes/strength.png"
                tabs = ["combat"]
                accepted_points = ["XP"]
                min_level = 1
                max_level = 10
                starting_level = 1
                cost = 1
                [[listed_attributes.extra_attributes]]
                attribute = "statlog:target_invulnerability_ticks"
                increment_value = -0.6
                level_values = ["5:4"]
                """);
        AttributeDefinitions.load(file);
        if (AttributeDefinitions.all().size() != 1
                || !AttributeDefinitions.resolve("strength").attribute().equals("minecraft:generic.attack_damage")
                || !AttributeDefinitions.resolve("minecraft:generic.attack_damage").tabs().equals(java.util.List.of("combat"))
                || AttributeDefinitions.tabs().get("combat").visible()
                || AttributeDefinitions.resolve("strength").extraAttributes().getFirst().bonus(5, 1, 10) != -6
                || AttributeDefinitions.resolve("strength").extraAttributes().getFirst().bonus(4, 1, 10) != -1.8)
            throw new AssertionError("Older attribute config fields lost compatibility");

        Files.writeString(file, """
                [[listed_attributes]]
                attribute = "minecraft:generic.max_health"
                key = "health"
                name = "Health"
                icon = "health.png"
                """);
        AttributeDefinitions.load(file);
        if (!AttributeDefinitions.all().isEmpty())
            throw new AssertionError("Stat without required currency was accepted");

        Files.writeString(file, """
                [[listed_attributes]]
                attribute = "minecraft:generic.attack_damage"
                key = "custom"
                currency = "XP"
                tab = "removed"
                """);
        AttributeDefinitions.load(file);
        if (AttributeDefinitions.all().size() != 1 || !AttributeDefinitions.tabs().isEmpty()
                || !AttributeDefinitions.resolve("custom").tabs().isEmpty())
            throw new AssertionError("Removing a tab also removed its stat");

        Files.writeString(file, "");
        AttributeDefinitions.load(file);
        if (!AttributeDefinitions.all().isEmpty() || !AttributeDefinitions.tabs().isEmpty()
                || !AttributeDefinitions.currencies().isEmpty())
            throw new AssertionError("Empty config kept bundled entries");
    }

    private static int count(Object entries) {
        return entries instanceof List<?> list ? list.size() : 0;
    }
}
