package xyz.beengoo.cosmeticswizard.manager;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import lombok.extern.slf4j.Slf4j;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import xyz.beengoo.cosmeticswizard.CosmeticsWizard;
import xyz.beengoo.cosmeticswizard.core.Hat;

import java.io.*;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
public final class PlayerHatManager {

    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final Map<UUID, Hat> equippedHats = new ConcurrentHashMap<>();
    private final CosmeticsWizard plugin;
    private final File equippedHatsStorage;
    public PlayerHatManager(CosmeticsWizard plugin) {
        this.plugin = plugin;
        this.equippedHatsStorage = new File(plugin.getDataFolder(), "equippedHats.json");
        try {
            this.equippedHatsStorage.createNewFile();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public @Nullable Hat equipHat(@NotNull Player player, @NotNull Hat hat) {
        return equippedHats.put(player.getUniqueId(), hat);
    }

    public @Nullable Hat removeHat(@NotNull Player player) {
        return equippedHats.remove(player.getUniqueId());
    }

    public @NotNull Optional<Hat> getEquippedHat(@NotNull Player player) {
        return Optional.ofNullable(equippedHats.get(player.getUniqueId()));
    }

    public @Nullable Hat getEquippedHat(@NotNull UUID playerId) {
        return equippedHats.get(playerId);
    }

    public boolean hasHatEquipped(@NotNull Player player) {
        return equippedHats.containsKey(player.getUniqueId());
    }

    public void clearAll() {
        equippedHats.clear();
    }

    public int size() {
        return equippedHats.size();
    }

    public void save(){
        try (Writer writer = new FileWriter(equippedHatsStorage)) {
            Map<String, String> simplifiedHatsData = new HashMap<>();
            equippedHats.forEach((uuid, hat) -> simplifiedHatsData.put(uuid.toString(), hat.getId()));

            gson.toJson(simplifiedHatsData, writer);
        } catch (Throwable e) {
            // ignore
        }
    }

    public void load(){
        try (Reader reader = new FileReader(equippedHatsStorage)){
            Map<String, String> equippedHats = gson.fromJson(reader, Map.class);
            if (equippedHats != null) {
                equippedHats.forEach((uuid, hatId) -> {
                    Optional<Hat> hat = plugin.getHatRegistry().get(hatId);
                    if (hat.isEmpty()) {
                        log.warn("Unable to find hat with id {}", hatId);
                    } else {
                        this.equippedHats.put(UUID.fromString(uuid), hat.get());
                    }
                });
                log.info("Loaded {} players preferences", equippedHats.size());
            }
        } catch (Throwable e) {
            // ignored
        }
    }
}
