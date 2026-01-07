package xyz.beengoo.cosmeticswizard.listener;

import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Prevents cosmetic items from being obtained or manipulated in creative mode.
 * In creative mode, clients think packet-based fake items are real and allow
 * players to pick them up. This listener detects and destroys these "loose cosmetics".
 */
public final class CosmeticCleanupListener implements Listener {

    private static final NamespacedKey COSMETIC_KEY = new NamespacedKey("cosmeticswizard", "is_cosmetic");

    private final Plugin plugin;

    public CosmeticCleanupListener(Plugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Checks if an item is a cosmetic item.
     */
    private static boolean isCosmeticItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta.getPersistentDataContainer().has(COSMETIC_KEY, PersistentDataType.BYTE);
    }

    /**
     * Prevents cosmetic items from being moved in inventory.
     * This is the primary defense against creative mode duplication.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        // Only applies to creative mode players
        if (player.getGameMode() != GameMode.CREATIVE) {
            return;
        }

        // Check cursor item (item being moved)
        ItemStack cursor = event.getCursor();
        if (isCosmeticItem(cursor)) {
            event.setCancelled(true);
            player.setItemOnCursor(null);
            return;
        }

        // Check clicked item
        ItemStack clicked = event.getCurrentItem();
        if (isCosmeticItem(clicked)) {
            event.setCancelled(true);
            event.setCurrentItem(null);
        }
    }

    /**
     * Prevents cosmetic items from being dragged in inventory.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        // Only applies to creative mode players
        if (player.getGameMode() != GameMode.CREATIVE) {
            return;
        }

        ItemStack dragged = event.getOldCursor();
        if (isCosmeticItem(dragged)) {
            event.setCancelled(true);
            player.setItemOnCursor(null);
        }
    }

    /**
     * Prevents cosmetic items from being dropped.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        ItemStack item = event.getItemDrop().getItemStack();
        if (isCosmeticItem(item)) {
            event.setCancelled(true);
            event.getItemDrop().remove();
        }
    }

    /**
     * Scans player inventory for loose cosmetic items and removes them.
     * This is a failsafe in case items slip through other checks.
     */
    public void cleanupLooseCosmetics(Player player) {
        // Scan entire inventory
        for (int i = 0; i < player.getInventory().getSize(); i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (isCosmeticItem(item)) {
                player.getInventory().setItem(i, null);
            }
        }

        // Check off-hand
        ItemStack offhand = player.getInventory().getItemInOffHand();
        if (isCosmeticItem(offhand)) {
            player.getInventory().setItemInOffHand(null);
        }
    }
}
