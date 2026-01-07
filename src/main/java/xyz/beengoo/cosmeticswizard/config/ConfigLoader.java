package xyz.beengoo.cosmeticswizard.config;

import lombok.extern.slf4j.Slf4j;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;
import xyz.beengoo.cosmeticswizard.core.Hat;
import xyz.beengoo.cosmeticswizard.core.HatRegistry;

import java.util.List;

@Slf4j
public final class ConfigLoader {

    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    public void loadHats(@NotNull ConfigurationSection config, @NotNull HatRegistry registry) {
        ConfigurationSection hatsSection = config.getConfigurationSection("hats");
        if (hatsSection == null) {
            log.warn("No 'hats' section found in config.yml");
            return;
        }

        int loaded = 0;
        for (String hatId : hatsSection.getKeys(false)) {
            try {
                Hat hat = loadHat(hatId, hatsSection.getConfigurationSection(hatId));
                if (hat != null) {
                    registry.registerOrReplace(hat);
                    loaded++;
                    log.info("Loaded hat: {}", hatId);
                }
            } catch (Exception e) {
                log.error("Failed to load hat '{}': {}", hatId, e.getMessage(), e);
            }
        }

        log.info("Loaded {} hat(s) from configuration", loaded);
    }

    private Hat loadHat(@NotNull String id, ConfigurationSection section) {
        if (section == null) {
            log.warn("Hat '{}' has no configuration section", id);
            return null;
        }

        Hat.Builder builder = Hat.builder(id);

        // Load base material (defaults to PAPER)
        String materialName = section.getString("item", "PAPER");
        try {
            Material material = Material.valueOf(materialName.toUpperCase());
            builder.baseMaterial(material);
        } catch (IllegalArgumentException e) {
            log.warn("Invalid material '{}' for hat '{}', using PAPER", materialName, id);
        }

        // Item model is required - use the hat ID as the model namespace if not specified
        String itemModel = section.getString("item_model", id);
        builder.itemModel(itemModel);

        // Load display name
        String itemName = section.getString("item_name");
        if (itemName != null && !itemName.isEmpty()) {
            Component nameComponent = miniMessage.deserialize(itemName);
            builder.displayName(nameComponent);
        }

        // Load lore (each line as separate component)
        List<String> loreLines = section.getStringList("item_lore");
        if (!loreLines.isEmpty()) {
            List<Component> loreComponents = new java.util.ArrayList<>();
            for (String line : loreLines) {
                loreComponents.add(miniMessage.deserialize(line));
            }
            builder.lore(loreComponents);
        }

        return builder.build();
    }
}
