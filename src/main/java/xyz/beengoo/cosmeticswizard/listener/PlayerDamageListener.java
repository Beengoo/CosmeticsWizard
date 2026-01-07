package xyz.beengoo.cosmeticswizard.listener;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.wrappers.EnumWrappers;
import com.comphenix.protocol.wrappers.Pair;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import xyz.beengoo.cosmeticswizard.manager.PlayerHatManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Listens for player damage events and temporarily reveals real helmet.
 * When a player with a hat gets hurt by another entity, their real helmet
 * is shown for the configured duration before the hat reappears.
 */
public final class PlayerDamageListener implements Listener {

    private final PlayerHatManager hatManager;
    private final Plugin plugin;
    private final boolean enabled;
    private final long durationMillis;
    private final Set<UUID> revealedPlayers = ConcurrentHashMap.newKeySet();

    public PlayerDamageListener(PlayerHatManager hatManager, Plugin plugin, boolean enabled, int durationSeconds) {
        this.hatManager = hatManager;
        this.plugin = plugin;
        this.enabled = enabled;
        this.durationMillis = durationSeconds * 1000L;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDamage(EntityDamageByEntityEvent event) {
        if (!enabled) {
            return;
        }
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!hatManager.hasHatEquipped(player)) {
            return;
        }
        ItemStack realHelmet = player.getInventory().getHelmet();
        if (realHelmet == null || realHelmet.getType().isAir()) {
            return;
        }
        if (revealedPlayers.contains(player.getUniqueId())) {
            return;
        }
        revealHelmet(player);
    }
    public boolean isHelmetRevealed(@NotNull UUID playerId) {
        return revealedPlayers.contains(playerId);
    }

    /**
     * Activates helmet reveal for a player.
     *
     * @param player the player
     */
    private void revealHelmet(@NotNull Player player) {
        revealedPlayers.add(player.getUniqueId());
        sendEquipmentUpdate(player);

        // Schedule task to restore hat after duration
        player.getScheduler().runDelayed(plugin, (task) -> {
            if (player.isOnline() && hatManager.hasHatEquipped(player)) {
                revealedPlayers.remove(player.getUniqueId());
                sendEquipmentUpdate(player);
            }
        }, null, durationMillis / 50L);
    }

    /**
     * Sends equipment update packet to refresh helmet visual.
     */
    private void sendEquipmentUpdate(Player player) {
        try {
            PacketContainer packet = ProtocolLibrary.getProtocolManager()
                    .createPacket(PacketType.Play.Server.ENTITY_EQUIPMENT);

            packet.getIntegers().write(0, player.getEntityId());

            List<Pair<EnumWrappers.ItemSlot, ItemStack>> equipment = new ArrayList<>();

            // Send HEAD slot
            ItemStack helmet = player.getInventory().getHelmet();
            equipment.add(new Pair<>(EnumWrappers.ItemSlot.HEAD,
                    helmet != null ? helmet : new ItemStack(Material.AIR)));

            packet.getSlotStackPairLists().write(0, equipment);

            // Send to all nearby players
            for (Player viewer : player.getWorld().getPlayers()) {
                if (viewer.canSee(player)) {
                    ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
