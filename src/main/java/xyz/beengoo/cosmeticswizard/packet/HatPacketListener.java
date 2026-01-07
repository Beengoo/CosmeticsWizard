package xyz.beengoo.cosmeticswizard.packet;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketEvent;
import com.comphenix.protocol.wrappers.EnumWrappers;
import com.comphenix.protocol.wrappers.Pair;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import lombok.extern.slf4j.Slf4j;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import xyz.beengoo.cosmeticswizard.core.Hat;
import xyz.beengoo.cosmeticswizard.manager.PlayerHatManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Simple packet interceptor that modifies ENTITY_EQUIPMENT packets.
 * Replaces helmet visual with hat while preserving real helmet functionality.
 */
@Slf4j
public final class HatPacketListener extends PacketAdapter {

    private static final NamespacedKey COSMETIC_KEY = new NamespacedKey("cosmeticswizard", "is_cosmetic");

    private final PlayerHatManager hatManager;
    private final xyz.beengoo.cosmeticswizard.listener.PlayerDamageListener damageListener;

    public HatPacketListener(Plugin plugin, PlayerHatManager hatManager, xyz.beengoo.cosmeticswizard.listener.PlayerDamageListener damageListener) {
        super(plugin, ListenerPriority.NORMAL, PacketType.Play.Server.ENTITY_EQUIPMENT);
        this.hatManager = hatManager;
        this.damageListener = damageListener;
    }

    @Override
    public void onPacketSending(PacketEvent event) {
        try {
            int entityId = event.getPacket().getIntegers().read(0);

            Player targetPlayer = findPlayer(event.getPlayer(), entityId);
            if (targetPlayer == null) {
                return;
            }

            Hat hat = hatManager.getEquippedHat(targetPlayer.getUniqueId());
            if (hat == null) {
                return;
            }

            // Don't replace helmet with hat if player is in reveal mode
            if (damageListener.isHelmetRevealed(targetPlayer.getUniqueId())) {
                return;
            }

            List<Pair<EnumWrappers.ItemSlot, ItemStack>> equipment =
                event.getPacket().getSlotStackPairLists().read(0);

            if (equipment == null || equipment.isEmpty()) {
                return;
            }

            List<Pair<EnumWrappers.ItemSlot, ItemStack>> modified = new ArrayList<>();
            boolean changed = false;

            for (Pair<EnumWrappers.ItemSlot, ItemStack> pair : equipment) {
                if (pair.getFirst() == EnumWrappers.ItemSlot.HEAD) {
                    ItemStack hatItem = createHatItem(hat, targetPlayer);
                    modified.add(new Pair<>(EnumWrappers.ItemSlot.HEAD, hatItem));
                    changed = true;
                } else {
                    modified.add(pair);
                }
            }

            // Write modified equipment back to packet
            if (changed) {
                event.getPacket().getSlotStackPairLists().write(0, modified);
            }

        } catch (Exception e) {
            log.error("Error in hat packet listener", e);
        }
    }

    /**
     * Creates a hat item with lore showing the real helmet equipped.
     */
    private ItemStack createHatItem(Hat hat, Player player) {
        ItemStack hatItem = hat.toItemStack();
        ItemMeta meta = hatItem.getItemMeta();
        if (meta == null) {
            return hatItem;
        }

        // Build lore list
        List<Component> lore = new ArrayList<>();

        // Add original hat lore from config
        List<Component> originalLore = hat.getLore();
        if (originalLore != null && !originalLore.isEmpty()) {
            lore.addAll(originalLore);
        }

        // Add real helmet info
        ItemStack realHelmet = player.getInventory().getHelmet();
        lore.add(Component.empty());

        if (realHelmet != null && !realHelmet.getType().isAir()) {
            // Helmet name (custom or translatable)
            Component helmetName;
            if (realHelmet.hasItemMeta() && realHelmet.getItemMeta().hasDisplayName()) {
                helmetName = realHelmet.getItemMeta().displayName();
            } else {
                helmetName = Component.translatable(realHelmet.translationKey());
            }

            lore.add(Component.text("Real Helmet: ", NamedTextColor.DARK_GRAY, TextDecoration.ITALIC)
                    .append(helmetName.color(NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));

            // Durability
            if (realHelmet.getType().getMaxDurability() > 0 && realHelmet.hasItemMeta()) {
                org.bukkit.inventory.meta.Damageable damageable =
                    (org.bukkit.inventory.meta.Damageable) realHelmet.getItemMeta();
                int remaining = realHelmet.getType().getMaxDurability() - damageable.getDamage();

                lore.add(Component.text("Durability: ", NamedTextColor.DARK_GRAY, TextDecoration.ITALIC)
                        .append(Component.text(remaining + "/" + realHelmet.getType().getMaxDurability())
                                .color(NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
            }

            // Enchantments
            if (!realHelmet.getEnchantments().isEmpty()) {
                lore.add(Component.text("Enchantments:", NamedTextColor.DARK_GRAY, TextDecoration.ITALIC));
                for (Map.Entry<Enchantment, Integer> entry : realHelmet.getEnchantments().entrySet()) {
                    String key = "enchantment." + entry.getKey().getKey().getNamespace() + "." + entry.getKey().getKey().getKey();
                    Component enchant = Component.text("  ", NamedTextColor.DARK_GRAY, TextDecoration.ITALIC)
                            .append(Component.translatable(key).color(NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));

                    if (entry.getValue() > 1) {
                        enchant = enchant.append(Component.text(" " + getRomanNumeral(entry.getValue()))
                                .color(NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
                    }
                    lore.add(enchant);
                }
            }
        } else {
            lore.add(Component.text("Real Helmet: ", NamedTextColor.DARK_GRAY, TextDecoration.ITALIC)
                    .append(Component.text("None").color(NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
        }

        meta.lore(lore);

        // Mark as cosmetic
        meta.getPersistentDataContainer().set(COSMETIC_KEY, PersistentDataType.BYTE, (byte) 1);

        hatItem.setItemMeta(meta);
        hatItem.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData()
                .addString(hat.getItemModel())
                .build());
        return hatItem;
    }

    /**
     * Finds a player by entity ID.
     */
    private Player findPlayer(Player viewer, int entityId) {
        // Check all players visible to the viewer
        for (Player player : viewer.getWorld().getPlayers()) {
            if (player.getEntityId() == entityId) {
                return player;
            }
        }
        return null;
    }

    /**
     * Converts number to Roman numerals.
     */
    private String getRomanNumeral(int number) {
        return switch (number) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            case 6 -> "VI";
            case 7 -> "VII";
            case 8 -> "VIII";
            case 9 -> "IX";
            case 10 -> "X";
            default -> String.valueOf(number);
        };
    }
}
