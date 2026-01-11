package xyz.beengoo.cosmeticswizard.listener;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.wrappers.EnumWrappers;
import com.comphenix.protocol.wrappers.Pair;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import xyz.beengoo.cosmeticswizard.CosmeticsWizard;
import xyz.beengoo.cosmeticswizard.manager.PlayerHatManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerListener implements Listener {

    private static final NamespacedKey COSMETIC_KEY = new NamespacedKey("cosmeticswizard", "is_cosmetic");


    private final PlayerHatManager hatManager;
    private final CosmeticsWizard plugin;
    private final boolean enabled;
    private final long durationMillis;
    private final Set<UUID> revealedPlayers = ConcurrentHashMap.newKeySet();

    public PlayerListener(PlayerHatManager hatManager, CosmeticsWizard plugin, boolean enabled, int durationSeconds) {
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

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        plugin.resyncAllHats();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        ItemStack item = event.getItemDrop().getItemStack();
        if (isCosmeticItem(item)) {
            event.setCancelled(true);
            event.getItemDrop().remove();
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (player.getGameMode() != GameMode.CREATIVE) {
            return;
        }

        ItemStack cursor = event.getCursor();
        if (isCosmeticItem(cursor)) {
            event.setCancelled(true);
            player.setItemOnCursor(null);
            return;
        }

        ItemStack clicked = event.getCurrentItem();
        if (isCosmeticItem(clicked)) {
            event.setCancelled(true);
            event.setCurrentItem(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (player.getGameMode() != GameMode.CREATIVE) {
            return;
        }

        ItemStack dragged = event.getOldCursor();
        if (isCosmeticItem(dragged)) {
            event.setCancelled(true);
            player.setItemOnCursor(null);
        }
    }

    private static boolean isCosmeticItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta.getPersistentDataContainer().has(COSMETIC_KEY, PersistentDataType.BYTE);
    }

    public boolean isHelmetRevealed(@NotNull UUID playerId) {
        return revealedPlayers.contains(playerId);
    }

    private void revealHelmet(@NotNull Player player) {
        revealedPlayers.add(player.getUniqueId());
        sendEquipmentUpdate(player);

        player.getScheduler().runDelayed(plugin, (task) -> {
            if (player.isOnline() && hatManager.hasHatEquipped(player)) {
                revealedPlayers.remove(player.getUniqueId());
                sendEquipmentUpdate(player);
            }
        }, null, durationMillis / 50L);
    }

    private void sendEquipmentUpdate(Player player) {
        try {
            PacketContainer packet = ProtocolLibrary.getProtocolManager()
                    .createPacket(PacketType.Play.Server.ENTITY_EQUIPMENT);

            packet.getIntegers().write(0, player.getEntityId());

            List<Pair<EnumWrappers.ItemSlot, ItemStack>> equipment = new ArrayList<>();

            ItemStack helmet = player.getInventory().getHelmet();
            equipment.add(new Pair<>(EnumWrappers.ItemSlot.HEAD,
                    helmet != null ? helmet : new ItemStack(Material.AIR)));

            packet.getSlotStackPairLists().write(0, equipment);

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
