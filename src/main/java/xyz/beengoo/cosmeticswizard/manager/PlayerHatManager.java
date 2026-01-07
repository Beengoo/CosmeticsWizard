package xyz.beengoo.cosmeticswizard.manager;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import xyz.beengoo.cosmeticswizard.core.Hat;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerHatManager {

    private final Map<UUID, Hat> equippedHats = new ConcurrentHashMap<>();

    /**
     * Equips a hat for a player.
     *
     * @param player the player
     * @param hat the hat to equip
     * @return the previously equipped hat, if any
     */
    public @Nullable Hat equipHat(@NotNull Player player, @NotNull Hat hat) {
        return equippedHats.put(player.getUniqueId(), hat);
    }

    /**
     * Removes the hat from a player.
     *
     * @param player the player
     * @return the hat that was removed, if any
     */
    public @Nullable Hat removeHat(@NotNull Player player) {
        return equippedHats.remove(player.getUniqueId());
    }

    /**
     * Gets the hat a player is currently wearing.
     *
     * @param player the player
     * @return the equipped hat, or empty if none
     */
    public @NotNull Optional<Hat> getEquippedHat(@NotNull Player player) {
        return Optional.ofNullable(equippedHats.get(player.getUniqueId()));
    }

    /**
     * Gets the hat a player is currently wearing.
     *
     * @param playerId the player's UUID
     * @return the equipped hat, or null if none
     */
    public @Nullable Hat getEquippedHat(@NotNull UUID playerId) {
        return equippedHats.get(playerId);
    }

    /**
     * Checks if a player has a hat equipped.
     *
     * @param player the player
     * @return true if the player has a hat equipped
     */
    public boolean hasHatEquipped(@NotNull Player player) {
        return equippedHats.containsKey(player.getUniqueId());
    }

    /**
     * Clears all equipped hats.
     */
    public void clearAll() {
        equippedHats.clear();
    }

    /**
     * Gets the number of players with hats equipped.
     *
     * @return the count
     */
    public int size() {
        return equippedHats.size();
    }
}
