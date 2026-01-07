package xyz.beengoo.cosmeticswizard;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.wrappers.EnumWrappers;
import com.comphenix.protocol.wrappers.Pair;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import xyz.beengoo.cosmeticswizard.command.HatCommand;
import xyz.beengoo.cosmeticswizard.config.ConfigLoader;
import xyz.beengoo.cosmeticswizard.core.HatRegistry;
import xyz.beengoo.cosmeticswizard.listener.CosmeticCleanupListener;
import xyz.beengoo.cosmeticswizard.listener.EquipmentChangeListener;
import xyz.beengoo.cosmeticswizard.listener.PlayerDamageListener;
import xyz.beengoo.cosmeticswizard.manager.PlayerHatManager;
import xyz.beengoo.cosmeticswizard.packet.HatPacketListener;

import java.util.ArrayList;
import java.util.List;

@Slf4j
public final class CosmeticsWizard extends JavaPlugin implements Listener {

    @Getter
    private HatRegistry hatRegistry;
    @Getter
    private PlayerHatManager hatManager;
    private HatPacketListener packetListener;
    private PlayerDamageListener damageListener;
    private ScheduledTask resyncTask;

    @Override
    public void onEnable() {
        // Check for ProtocolLib dependency
        if (getServer().getPluginManager().getPlugin("ProtocolLib") == null) {
            log.error("ProtocolLib is required but not found! Disabling plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        // Save default configuration
        saveDefaultConfig();

        // Initialize core components
        this.hatRegistry = new HatRegistry();
        this.hatManager = new PlayerHatManager();

        // Load configuration
        ConfigLoader configLoader = new ConfigLoader();
        configLoader.loadHats(getConfig(), hatRegistry);

        // Load helmet reveal settings
        boolean helmetRevealEnabled = getConfig().getBoolean("helmet_reveal.enabled", true);
        int helmetRevealDuration = getConfig().getInt("helmet_reveal.duration", 5);
        if (helmetRevealDuration < 1) {
            log.warn("Invalid helmet reveal duration '{}', using default (5 seconds)", helmetRevealDuration);
            helmetRevealDuration = 5;
        }
        log.info("Helmet reveal: enabled={}, duration={}s", helmetRevealEnabled, helmetRevealDuration);

        // Initialize damage listener (needed by packet listener)
        this.damageListener = new PlayerDamageListener(hatManager, this, helmetRevealEnabled, helmetRevealDuration);

        // Register packet listener (handles all visual hat logic)
        ProtocolManager protocolManager = ProtocolLibrary.getProtocolManager();
        this.packetListener = new HatPacketListener(this, hatManager, damageListener);
        protocolManager.addPacketListener(packetListener);
        log.info("Registered packet listener for hat rendering");

        // Register command
        HatCommand hatCommand = new HatCommand(hatRegistry, hatManager, this);
        getCommand("hat").setExecutor(hatCommand);
        getCommand("hat").setTabCompleter(hatCommand);
        log.info("Registered /hat command");

        // Register event listeners
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new EquipmentChangeListener(hatManager, this), this);
        getServer().getPluginManager().registerEvents(new CosmeticCleanupListener(this), this);
        getServer().getPluginManager().registerEvents(damageListener, this);
        log.info("Registered event listeners");

        // Start periodic resync task (every 5 seconds = 100 ticks)
        this.resyncTask = getServer().getGlobalRegionScheduler().runAtFixedRate(this, (task) -> {
            resyncAllHats();
        }, 100L, 100L);
        log.info("Started periodic hat resync task (5 second interval)");

        log.info("CosmeticsWizard enabled successfully!");
        log.info("Loaded {} hat(s), Folia-compatible mode active", hatRegistry.size());
    }

    @Override
    public void onDisable() {
        // Cancel resync task
        if (resyncTask != null) {
            resyncTask.cancel();
            log.info("Cancelled periodic resync task");
        }

        // Unregister packet listener
        if (packetListener != null) {
            ProtocolManager protocolManager = ProtocolLibrary.getProtocolManager();
            protocolManager.removePacketListener(packetListener);
            log.info("Unregistered packet listener");
        }

        // Clear all equipped hats
        if (hatManager != null) {
            hatManager.clearAll();
        }

        log.info("CosmeticsWizard disabled successfully!");
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        // Clean up player data when they leave
        hatManager.removeHat(event.getPlayer());
    }

    /**
     * Resyncs hats for all online players with hats equipped.
     * This prevents visual desyncs that can occasionally occur.
     */
    private void resyncAllHats() {
        for (Player player : getServer().getOnlinePlayers()) {
            if (hatManager.hasHatEquipped(player)) {
                sendEquipmentUpdate(player);
            }
        }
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
            log.error("Error sending equipment update for {}", player.getName(), e);
        }
    }
}

