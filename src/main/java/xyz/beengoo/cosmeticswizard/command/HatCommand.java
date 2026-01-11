package xyz.beengoo.cosmeticswizard.command;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.wrappers.EnumWrappers;
import com.comphenix.protocol.wrappers.Pair;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import xyz.beengoo.cosmeticswizard.CosmeticsWizard;
import xyz.beengoo.cosmeticswizard.config.ConfigLoader;
import xyz.beengoo.cosmeticswizard.config.MessagesConfig;
import xyz.beengoo.cosmeticswizard.core.Hat;
import xyz.beengoo.cosmeticswizard.core.HatRegistry;
import xyz.beengoo.cosmeticswizard.manager.PlayerHatManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public final class HatCommand implements CommandExecutor, TabCompleter {

    private final HatRegistry hatRegistry;
    private final PlayerHatManager hatManager;
    private final MessagesConfig messages;
    private final CosmeticsWizard plugin;

    public HatCommand(HatRegistry hatRegistry, PlayerHatManager hatManager, MessagesConfig messages, CosmeticsWizard plugin) {
        this.hatRegistry = hatRegistry;
        this.hatManager = hatManager;
        this.messages = messages;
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
                sender.sendMessage(messages.getMessage("commands.hat.unknown"));
                return true;
        }
    }

    private boolean handleEquip(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(messages.getMessage("commands.hat.equip.only-players"));
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(messages.getMessage("commands.hat.equip.usage"));
            return true;
        }

        String hatId = args[1];
        Hat hat = hatRegistry.getOrNull(hatId);

        if (hat == null) {
            sender.sendMessage(messages.getMessage("commands.hat.equip.not-found", "hat_id", hatId));
            return true;
        }

        String permission = "cw.hat." + hatId;
        if (!player.hasPermission(permission) && !player.hasPermission("cw.hat.*")) {
            sender.sendMessage(messages.getMessage("commands.hat.equip.no-permission"));
            return true;
        }

        hatManager.equipHat(player, hat);
        hatManager.save();

        sendEquipmentUpdate(player);

        Component hatDisplay = hat.getDisplayName() != null ? hat.getDisplayName() : Component.text(hatId);
        sender.sendMessage(messages.getMessage("commands.hat.equip.success", "hat", hatDisplay));

        if (player.getGameMode() == GameMode.CREATIVE) {
            player.sendMessage(messages.getMessage("commands.hat.equip.creative-warning"));
        }

        return true;
    }

    private boolean handleGive(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!sender.hasPermission("cw.command.give")) {
            sender.sendMessage(messages.getMessage("commands.hat.give.no-permission"));
            return true;
        }

        if (args.length < 3) {
            sender.sendMessage(messages.getMessage("commands.hat.give.usage"));
            return true;
        }

        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage(messages.getMessage("commands.hat.give.player-not-found"));
            return true;
        }

        String hatId = args[2];
        Hat hat = hatRegistry.getOrNull(hatId);

        if (hat == null) {
            sender.sendMessage(messages.getMessage("commands.hat.give.not-found", "hat_id", hatId));
            return true;
        }

        target.getInventory().addItem(hat.toItemStack());

        Component hatDisplay = hat.getDisplayName() != null ? hat.getDisplayName() : Component.text(hatId);
        sender.sendMessage(messages.getMessage("commands.hat.give.success", "player", target.getName(), "hat", hatDisplay));
        target.sendMessage(messages.getMessage("commands.hat.give.received", "hat", hatDisplay));
        return true;
    }

    private boolean handleRemove(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(messages.getMessage("commands.hat.remove.only-players"));
            return true;
        }

        if (!hatManager.hasHatEquipped(player)) {
            sender.sendMessage(messages.getMessage("commands.hat.remove.not-equipped"));
            return true;
        }

        hatManager.removeHat(player);

        sendHeadSlotUpdate(player);

        sender.sendMessage(messages.getMessage("commands.hat.remove.success"));
        return true;
    }


    private void sendHeadSlotUpdate(Player player) {
        try {
            PacketContainer packet = ProtocolLibrary.getProtocolManager()
                    .createPacket(PacketType.Play.Server.ENTITY_EQUIPMENT);

            packet.getIntegers().write(0, player.getEntityId());

            List<Pair<EnumWrappers.ItemSlot, ItemStack>> equipment = new ArrayList<>();

            ItemStack helmet = player.getInventory().getHelmet();
            equipment.add(new Pair<>(EnumWrappers.ItemSlot.HEAD,
                    helmet != null ? helmet : new ItemStack(org.bukkit.Material.AIR)));

            packet.getSlotStackPairLists().write(0, equipment);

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
            sender.sendMessage(messages.getMessage("commands.hat.list.no-hats"));
            return true;
        }

        sender.sendMessage(messages.getMessage("commands.hat.list.header", "count", hatRegistry.size()));

        for (String hatId : hatRegistry.getAllIds()) {
            Hat hat = hatRegistry.getOrNull(hatId);
            if (hat != null) {
                if (hat.getDisplayName() != null) {
                    sender.sendMessage(messages.getMessage("commands.hat.list.entry-with-name",
                        "hat_id", hatId,
                        "hat", hat.getDisplayName()));
                } else {
                    sender.sendMessage(messages.getMessage("commands.hat.list.entry", "hat_id", hatId));
                }
            }
        }
        return true;
    }

    private boolean handleReload(@NotNull CommandSender sender) {
        if (!sender.hasPermission("cw.command.reload")) {
            sender.sendMessage(messages.getMessage("commands.hat.reload.no-permission"));
            return true;
        }

        try {
            plugin.reloadConfig();

            hatRegistry.clear();
            ConfigLoader configLoader = new ConfigLoader();
            configLoader.loadHats(plugin.getConfig(), hatRegistry);

            plugin.getMessagesConfig().load(plugin);

            for (Player player : plugin.getServer().getOnlinePlayers()) {
                if (hatManager.hasHatEquipped(player)) {
                    sendEquipmentUpdate(player);
                }
            }

            sender.sendMessage(messages.getMessage("commands.hat.reload.success", "count", hatRegistry.size()));

        } catch (Exception e) {
            sender.sendMessage(messages.getMessage("commands.hat.reload.failed", "error", e.getMessage()));
            plugin.getLogger().severe("Failed to reload configuration: " + e.getMessage());
            e.printStackTrace();
        }

        return true;
    }

    private void sendHelp(@NotNull CommandSender sender) {
        sender.sendMessage(messages.getMessage("commands.hat.help.header"));
        sender.sendMessage(messages.getMessage("commands.hat.help.equip"));
        sender.sendMessage(messages.getMessage("commands.hat.help.remove"));
        sender.sendMessage(messages.getMessage("commands.hat.help.list"));

        if (sender.hasPermission("cw.command.give")) {
            sender.sendMessage(messages.getMessage("commands.hat.help.give"));
        }
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            completions.addAll(Arrays.asList("equip", "give", "remove", "list"));
            if (sender.hasPermission("cw.command.reload")) {
                completions.add("reload");
            }
        } else if (args.length == 2) {
            String subcommand = args[0].toLowerCase();

            if ("equip".equals(subcommand)) {
                completions.addAll(hatRegistry.getAllIds().stream()
                        .filter(id -> sender.hasPermission("cw.hat." + id) || sender.hasPermission("cw.hat.*"))
                        .collect(Collectors.toList()));
            } else if ("give".equals(subcommand) && sender.hasPermission("cw.command.give")) {
                completions.addAll(Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .collect(Collectors.toList()));
            }
        } else if (args.length == 3 && "give".equals(args[0].toLowerCase())) {
            completions.addAll(hatRegistry.getAllIds());
        }

        String input = args[args.length - 1].toLowerCase();
        return completions.stream()
                .filter(s -> s.toLowerCase().startsWith(input))
                .collect(Collectors.toList());
    }

    private void sendEquipmentUpdate(Player player) {
        try {
            PacketContainer packet = ProtocolLibrary.getProtocolManager()
                    .createPacket(PacketType.Play.Server.ENTITY_EQUIPMENT);

            packet.getIntegers().write(0, player.getEntityId());

            List<Pair<EnumWrappers.ItemSlot, ItemStack>> equipment = new ArrayList<>();

            boolean hasHat = hatManager.hasHatEquipped(player);
            ItemStack helmet = player.getInventory().getHelmet();

            if (hasHat || (helmet != null && !helmet.getType().isAir())) {
                equipment.add(new Pair<>(EnumWrappers.ItemSlot.HEAD,
                    helmet != null ? helmet : new ItemStack(org.bukkit.Material.AIR)));
            }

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

            if (!equipment.isEmpty()) {
                packet.getSlotStackPairLists().write(0, equipment);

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
