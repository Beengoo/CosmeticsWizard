package xyz.beengoo.cosmeticswizard.command;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.wrappers.EnumWrappers;
import com.comphenix.protocol.wrappers.Pair;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import xyz.beengoo.cosmeticswizard.core.Hat;
import xyz.beengoo.cosmeticswizard.core.HatRegistry;
import xyz.beengoo.cosmeticswizard.manager.PlayerHatManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Main command handler for the /hat command.
 * Supports subcommands: equip, give, remove, list
 */
public final class HatCommand implements CommandExecutor, TabCompleter {

    private final HatRegistry hatRegistry;
    private final PlayerHatManager hatManager;
    private final org.bukkit.plugin.Plugin plugin;

    public HatCommand(HatRegistry hatRegistry, PlayerHatManager hatManager, org.bukkit.plugin.Plugin plugin) {
        this.hatRegistry = hatRegistry;
        this.hatManager = hatManager;
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                            @NotNull String label, @NotNull String[] args) {

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        String subcommand = args[0].toLowerCase();

        switch (subcommand) {
            case "equip":
                return handleEquip(sender, args);
            case "give":
                return handleGive(sender, args);
            case "remove":
                return handleRemove(sender, args);
            case "list":
                return handleList(sender);
            case "reload":
                return handleReload(sender);
            default:
                sender.sendMessage(Component.text("Unknown subcommand. Use /hat for help.")
                        .color(NamedTextColor.RED));
                return true;
        }
    }

    private boolean handleEquip(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Only players can equip hats!")
                    .color(NamedTextColor.RED));
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(Component.text("Usage: /hat equip <hat_id>")
                    .color(NamedTextColor.RED));
            return true;
        }

        String hatId = args[1];
        Hat hat = hatRegistry.getOrNull(hatId);

        if (hat == null) {
            sender.sendMessage(Component.text("Hat '" + hatId + "' not found!")
                    .color(NamedTextColor.RED));
            return true;
        }

        // Check permission
        String permission = "cw.hat." + hatId;
        if (!player.hasPermission(permission) && !player.hasPermission("cw.hat.*")) {
            sender.sendMessage(Component.text("You don't have permission to wear this hat!")
                    .color(NamedTextColor.RED));
            return true;
        }

        hatManager.equipHat(player, hat);

        // Send equipment update to all nearby players (packet listener will modify it)
        sendEquipmentUpdate(player);

        sender.sendMessage(Component.text("You equipped the ")
                .color(NamedTextColor.GREEN)
                .append(hat.getDisplayName() != null ? hat.getDisplayName() : Component.text(hatId))
                .append(Component.text(" hat!")));
        return true;
    }

    private boolean handleGive(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("cw.command.give")) {
            sender.sendMessage(Component.text("You don't have permission to use this command!")
                    .color(NamedTextColor.RED));
            return true;
        }

        if (args.length < 3) {
            sender.sendMessage(Component.text("Usage: /hat give <player> <hat_id>")
                    .color(NamedTextColor.RED));
            return true;
        }

        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage(Component.text("Player not found!")
                    .color(NamedTextColor.RED));
            return true;
        }

        String hatId = args[2];
        Hat hat = hatRegistry.getOrNull(hatId);

        if (hat == null) {
            sender.sendMessage(Component.text("Hat '" + hatId + "' not found!")
                    .color(NamedTextColor.RED));
            return true;
        }

        target.getInventory().addItem(hat.toItemStack());
        sender.sendMessage(Component.text("Gave ")
                .color(NamedTextColor.GREEN)
                .append(Component.text(target.getName()))
                .append(Component.text(" the "))
                .append(hat.getDisplayName() != null ? hat.getDisplayName() : Component.text(hatId))
                .append(Component.text(" hat!")));

        target.sendMessage(Component.text("You received a ")
                .color(NamedTextColor.GREEN)
                .append(hat.getDisplayName() != null ? hat.getDisplayName() : Component.text(hatId))
                .append(Component.text(" hat!")));
        return true;
    }

    private boolean handleRemove(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Only players can remove hats!")
                    .color(NamedTextColor.RED));
            return true;
        }

        if (!hatManager.hasHatEquipped(player)) {
            sender.sendMessage(Component.text("You don't have a hat equipped!")
                    .color(NamedTextColor.YELLOW));
            return true;
        }

        hatManager.removeHat(player);

        // Send HEAD slot update to clear visual (must be done after removal)
        sendHeadSlotUpdate(player);

        sender.sendMessage(Component.text("Hat removed!")
                .color(NamedTextColor.GREEN));
        return true;
    }

    /**
     * Sends only HEAD slot update - used for hat removal.
     */
    private void sendHeadSlotUpdate(Player player) {
        try {
            PacketContainer packet = ProtocolLibrary.getProtocolManager()
                    .createPacket(PacketType.Play.Server.ENTITY_EQUIPMENT);

            packet.getIntegers().write(0, player.getEntityId());

            List<Pair<EnumWrappers.ItemSlot, ItemStack>> equipment = new ArrayList<>();

            // Always send HEAD slot to update/clear the visual
            ItemStack helmet = player.getInventory().getHelmet();
            equipment.add(new Pair<>(EnumWrappers.ItemSlot.HEAD,
                    helmet != null ? helmet : new ItemStack(org.bukkit.Material.AIR)));

            packet.getSlotStackPairLists().write(0, equipment);

            // Send to all nearby players
            for (Player viewer : player.getWorld().getPlayers()) {
                if (viewer.canSee(player)) {
                    ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
                }
            }

        } catch (Exception e) {
            plugin.getLogger().warning("Failed to send head slot update: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private boolean handleList(@NotNull CommandSender sender) {
        if (hatRegistry.size() == 0) {
            sender.sendMessage(Component.text("No hats are currently loaded.")
                    .color(NamedTextColor.YELLOW));
            return true;
        }

        sender.sendMessage(Component.text("Available hats (" + hatRegistry.size() + "):")
                .color(NamedTextColor.GOLD));

        for (String hatId : hatRegistry.getAllIds()) {
            Hat hat = hatRegistry.getOrNull(hatId);
            if (hat != null) {
                Component message = Component.text("  - " + hatId)
                        .color(NamedTextColor.GRAY);
                if (hat.getDisplayName() != null) {
                    message = message.append(Component.text(" ("))
                            .append(hat.getDisplayName())
                            .append(Component.text(")"));
                }
                sender.sendMessage(message);
            }
        }
        return true;
    }

    private boolean handleReload(@NotNull CommandSender sender) {
        if (!sender.hasPermission("cw.command.reload")) {
            sender.sendMessage(Component.text("You don't have permission to use this command!")
                    .color(NamedTextColor.RED));
            return true;
        }

        sender.sendMessage(Component.text("Use /reload or restart the server to reload configuration.")
                .color(NamedTextColor.YELLOW));
        return true;
    }

    private void sendHelp(@NotNull CommandSender sender) {
        sender.sendMessage(Component.text("=== CosmeticsWizard Help ===")
                .color(NamedTextColor.GOLD));
        sender.sendMessage(Component.text("/hat equip <hat_id> - Equip a hat")
                .color(NamedTextColor.GRAY));
        sender.sendMessage(Component.text("/hat remove - Remove your current hat")
                .color(NamedTextColor.GRAY));
        sender.sendMessage(Component.text("/hat list - List all available hats")
                .color(NamedTextColor.GRAY));

        if (sender.hasPermission("cw.command.give")) {
            sender.sendMessage(Component.text("/hat give <player> <hat_id> - Give a hat item to a player")
                    .color(NamedTextColor.GRAY));
        }
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            // Subcommands
            completions.addAll(Arrays.asList("equip", "give", "remove", "list"));
            if (sender.hasPermission("cw.command.reload")) {
                completions.add("reload");
            }
        } else if (args.length == 2) {
            String subcommand = args[0].toLowerCase();

            if ("equip".equals(subcommand)) {
                // Show hats the player has permission for
                completions.addAll(hatRegistry.getAllIds().stream()
                        .filter(id -> sender.hasPermission("cw.hat." + id) || sender.hasPermission("cw.hat.*"))
                        .collect(Collectors.toList()));
            } else if ("give".equals(subcommand) && sender.hasPermission("cw.command.give")) {
                // Show online players
                completions.addAll(Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .collect(Collectors.toList()));
            }
        } else if (args.length == 3 && "give".equals(args[0].toLowerCase())) {
            // Show all hats for give command
            completions.addAll(hatRegistry.getAllIds());
        }

        // Filter based on what the player has typed
        String input = args[args.length - 1].toLowerCase();
        return completions.stream()
                .filter(s -> s.toLowerCase().startsWith(input))
                .collect(Collectors.toList());
    }

    /**
     * Sends equipment update packets to all nearby players and the player themselves.
     * The packet listener will intercept and modify these packets.
     */
    private void sendEquipmentUpdate(Player player) {
        try {
            // Create equipment packet
            PacketContainer packet = ProtocolLibrary.getProtocolManager()
                    .createPacket(PacketType.Play.Server.ENTITY_EQUIPMENT);

            // Set entity ID
            packet.getIntegers().write(0, player.getEntityId());

            // Build equipment list (all slots)
            List<Pair<EnumWrappers.ItemSlot, ItemStack>> equipment = new ArrayList<>();

            // ALWAYS add HEAD slot if player has a hat equipped (even if helmet is null/air)
            // This allows the packet listener to replace it with the hat
            boolean hasHat = hatManager.hasHatEquipped(player);
            ItemStack helmet = player.getInventory().getHelmet();

            if (hasHat || (helmet != null && !helmet.getType().isAir())) {
                // Send helmet slot (packet listener will replace with hat if equipped)
                equipment.add(new Pair<>(EnumWrappers.ItemSlot.HEAD,
                    helmet != null ? helmet : new ItemStack(org.bukkit.Material.AIR)));
            }

            // Add other equipment only if present
            ItemStack chestplate = player.getInventory().getChestplate();
            if (chestplate != null && !chestplate.getType().isAir()) {
                equipment.add(new Pair<>(EnumWrappers.ItemSlot.CHEST, chestplate));
            }

            ItemStack leggings = player.getInventory().getLeggings();
            if (leggings != null && !leggings.getType().isAir()) {
                equipment.add(new Pair<>(EnumWrappers.ItemSlot.LEGS, leggings));
            }

            ItemStack boots = player.getInventory().getBoots();
            if (boots != null && !boots.getType().isAir()) {
                equipment.add(new Pair<>(EnumWrappers.ItemSlot.FEET, boots));
            }

            ItemStack mainHand = player.getInventory().getItemInMainHand();
            if (mainHand != null && !mainHand.getType().isAir()) {
                equipment.add(new Pair<>(EnumWrappers.ItemSlot.MAINHAND, mainHand));
            }

            ItemStack offHand = player.getInventory().getItemInOffHand();
            if (offHand != null && !offHand.getType().isAir()) {
                equipment.add(new Pair<>(EnumWrappers.ItemSlot.OFFHAND, offHand));
            }

            // Only send if we have equipment to show
            if (!equipment.isEmpty()) {
                // Write equipment to packet
                packet.getSlotStackPairLists().write(0, equipment);

                // Send to all nearby players
                for (Player viewer : player.getWorld().getPlayers()) {
                    if (viewer.canSee(player)) {
                        ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
                    }
                }
            }

        } catch (Exception e) {
            plugin.getLogger().warning("Failed to send equipment update: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
