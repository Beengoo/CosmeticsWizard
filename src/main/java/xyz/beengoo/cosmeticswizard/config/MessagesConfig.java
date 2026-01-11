package xyz.beengoo.cosmeticswizard.config;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;

public final class MessagesConfig {

    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private final Map<String, String> messages = new HashMap<>();

    public void load(@NotNull Plugin plugin) {
        File messagesFile = new File(plugin.getDataFolder(), "messages.yml");

        if (!messagesFile.exists()) {
            try (InputStream in = plugin.getResource("messages.yml")) {
                if (in != null) {
                    Files.copy(in, messagesFile.toPath());
                    plugin.getLogger().info("Created default messages.yml");
                }
            } catch (IOException e) {
                plugin.getLogger().severe("Failed to create messages.yml: " + e.getMessage());
                return;
            }
        }

        FileConfiguration config = YamlConfiguration.loadConfiguration(messagesFile);
        loadMessagesRecursive(config, "");

        plugin.getLogger().info("Loaded " + messages.size() + " message(s) from messages.yml");
    }

    private void loadMessagesRecursive(ConfigurationSection config, String path) {
        for (String key : config.getKeys(false)) {
            String fullPath = path.isEmpty() ? key : path + "." + key;
            Object value = config.get(key);

            if (value instanceof String) {
                messages.put(fullPath, (String) value);
            } else if (config.isConfigurationSection(key)) {
                loadMessagesRecursive(config.getConfigurationSection(key), fullPath);
            }
        }
    }

    public Component getMessage(@NotNull String key) {
        String message = messages.getOrDefault(key, "<red>Missing message: " + key);
        return miniMessage.deserialize(message);
    }

    public Component getMessage(@NotNull String key, Object... placeholders) {
        String message = messages.getOrDefault(key, "<red>Missing message: " + key);

        for (int i = 0; i < placeholders.length - 1; i += 2) {
            String placeholder = "{" + placeholders[i] + "}";
            Object value = placeholders[i + 1];

            String valueStr;
            if (value instanceof Component) {
                valueStr = PlainTextComponentSerializer.plainText().serialize((Component) value);
            } else {
                valueStr = String.valueOf(value);
            }

            message = message.replace(placeholder, valueStr);
        }

        return miniMessage.deserialize(message);
    }

    public String getRawMessage(@NotNull String key) {
        return messages.getOrDefault(key, "Missing message: " + key);
    }
}
