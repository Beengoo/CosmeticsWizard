package xyz.beengoo.cosmeticswizard;

import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import xyz.beengoo.cosmeticswizard.command.HatCommand;
import xyz.beengoo.cosmeticswizard.config.ConfigLoader;
import xyz.beengoo.cosmeticswizard.core.HatRegistry;
import xyz.beengoo.cosmeticswizard.listener.CosmeticCleanupListener;
import xyz.beengoo.cosmeticswizard.listener.EquipmentChangeListener;
import xyz.beengoo.cosmeticswizard.manager.PlayerHatManager;
import xyz.beengoo.cosmeticswizard.packet.HatPacketListener;

@Slf4j
public final class CosmeticsWizard extends JavaPlugin implements Listener {

    @Getter
    private HatRegistry hatRegistry;
    @Getter
    private PlayerHatManager hatManager;
    private HatPacketListener packetListener;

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

        // Register packet listener (handles all visual hat logic)
        ProtocolManager protocolManager = ProtocolLibrary.getProtocolManager();
        this.packetListener = new HatPacketListener(this, hatManager);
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
        log.info("Registered event listeners");

        log.info("CosmeticsWizard enabled successfully!");
        log.info("Loaded {} hat(s), Folia-compatible mode active", hatRegistry.size());
    }

    @Override
    public void onDisable() {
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
}

