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
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import xyz.beengoo.cosmeticswizard.manager.PlayerHatManager;

import java.util.ArrayList;
import java.util.List;

public final class EquipmentChangeListener implements Listener {

    private final PlayerHatManager hatManager;
    private final Plugin plugin;

    public EquipmentChangeListener(PlayerHatManager hatManager, Plugin plugin) {
        this.hatManager = hatManager;
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        if (!hatManager.hasHatEquipped(player)) {
            return;
        }

        if (event.getClickedInventory() == null ||
            (event.getClickedInventory().getType() != InventoryType.PLAYER &&
             event.getClickedInventory().getType() != InventoryType.CRAFTING)) {
            return;
        }

        if (event.getSlot() != 39 && event.getSlot() != 5) {
            return;
        }

        ItemStack realHelmet = player.getInventory().getHelmet();
        ItemStack cursor = event.getCursor();

        boolean hasRealHelmet = realHelmet != null && !realHelmet.getType().isAir();
        boolean hasCursor = cursor != null && !cursor.getType().isAir();

        if (!hasRealHelmet && !hasCursor) {
            event.setCancelled(true);
            hatManager.removeHat(player);
            sendEquipmentUpdate(player);
            return;
        }


        if (hasRealHelmet || hasCursor) {
            player.getScheduler().runDelayed(plugin, (task) -> {
                if (player.isOnline() && hatManager.hasHatEquipped(player)) {
                    sendEquipmentUpdate(player);
                }
            }, null, 1L);
        }

        sendEquipmentUpdate(player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }

        if (!hatManager.hasHatEquipped(player)) {
            return;
        }

        player.getScheduler().runDelayed(plugin, (task) -> {
            if (player.isOnline() && hatManager.hasHatEquipped(player)) {
                sendEquipmentUpdate(player);
            }
        }, null, 1L);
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
