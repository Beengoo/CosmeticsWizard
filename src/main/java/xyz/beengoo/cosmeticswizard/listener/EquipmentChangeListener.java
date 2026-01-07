package xyz.beengoo.cosmeticswizard.listener;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.wrappers.EnumWrappers;
import com.comphenix.protocol.wrappers.Pair;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import xyz.beengoo.cosmeticswizard.manager.PlayerHatManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Listener for equipment changes and inventory interactions.
 * Handles hat removal and visual resyncing when opening inventories.
 */
public final class EquipmentChangeListener implements Listener {

    private final PlayerHatManager hatManager;
    private final Plugin plugin;

    public EquipmentChangeListener(PlayerHatManager hatManager, Plugin plugin) {
        this.hatManager = hatManager;
        this.plugin = plugin;
    }

    /**
     * Handles helmet slot interactions while hat is equipped.
     * - If no real helmet underneath: clicking removes the hat
     * - If has real helmet: allows helmet removal/placement, keeps hat on top
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        // Only care if player has hat equipped
        if (!hatManager.hasHatEquipped(player)) {
            return;
        }

        // Only care about clicks in player inventory
        if (event.getClickedInventory() == null ||
            (event.getClickedInventory().getType() != InventoryType.PLAYER &&
             event.getClickedInventory().getType() != InventoryType.CRAFTING)) {
            return;
        }

        // Check if clicking helmet slot (39 in inventory, 5 in crafting view)
        if (event.getSlot() != 39 && event.getSlot() != 5) {
            return;
        }

        // Get real helmet from server inventory
        ItemStack realHelmet = player.getInventory().getHelmet();
        ItemStack cursor = event.getCursor();

        boolean hasRealHelmet = realHelmet != null && !realHelmet.getType().isAir();
        boolean hasCursor = cursor != null && !cursor.getType().isAir();

        // Case 1: No real helmet and empty cursor (trying to take off visual hat only)
        if (!hasRealHelmet && !hasCursor) {
            event.setCancelled(true);
            // Remove hat and update visuals
            hatManager.removeHat(player);
            sendEquipmentUpdate(player);
            return;
        }

        // Case 2: Has real helmet OR has cursor (taking off/putting on real helmet)
        // Let the event proceed naturally, then resync to keep hat on top
        if (hasRealHelmet || hasCursor) {
            // Schedule resync after the helmet change completes
            player.getScheduler().runDelayed(plugin, (task) -> {
                if (player.isOnline() && hatManager.hasHatEquipped(player)) {
                    sendEquipmentUpdate(player);
                }
            }, null, 1L);
        }

        // In any other case update equipment
        sendEquipmentUpdate(player);
    }

    /**
     * Resyncs hat visual when player opens any inventory.
     * This fixes the issue where hats disappear when opening creative menu or other inventories.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }

        // Only resync if player has hat equipped
        if (!hatManager.hasHatEquipped(player)) {
            return;
        }

        // Schedule resync for next tick to ensure inventory is fully opened
        player.getScheduler().runDelayed(plugin, (task) -> {
            if (player.isOnline() && hatManager.hasHatEquipped(player)) {
                sendEquipmentUpdate(player);
            }
        }, null, 1L);
    }

    /**
     * Sends equipment update packet to refresh/clear hat visual.
     */
    private void sendEquipmentUpdate(Player player) {
        try {
            PacketContainer packet = ProtocolLibrary.getProtocolManager()
                    .createPacket(PacketType.Play.Server.ENTITY_EQUIPMENT);

            packet.getIntegers().write(0, player.getEntityId());

            List<Pair<EnumWrappers.ItemSlot, ItemStack>> equipment = new ArrayList<>();

            // Always send HEAD slot to clear the visual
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
