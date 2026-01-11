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
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import xyz.beengoo.cosmeticswizard.command.HatCommand;
import xyz.beengoo.cosmeticswizard.config.ConfigLoader;
import xyz.beengoo.cosmeticswizard.config.MessagesConfig;
import xyz.beengoo.cosmeticswizard.core.HatRegistry;
import xyz.beengoo.cosmeticswizard.listener.EquipmentChangeListener;
import xyz.beengoo.cosmeticswizard.listener.PlayerListener;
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
    @Getter
    private MessagesConfig messagesConfig;
    private HatPacketListener packetListener;
    private PlayerListener damageListener;
    private ScheduledTask resyncTask;

    @Override
    public void onEnable() {
        if (getServer().getPluginManager().getPlugin("ProtocolLib") == null) {
            log.error("ProtocolLib is required but not found! Disabling plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        saveDefaultConfig();

        this.hatRegistry = new HatRegistry();
        this.hatManager = new PlayerHatManager(this);
        this.messagesConfig = new MessagesConfig();

        messagesConfig.load(this);

        ConfigLoader configLoader = new ConfigLoader();
        configLoader.loadHats(getConfig(), hatRegistry);
        this.hatManager.load();

        boolean helmetRevealEnabled = getConfig().getBoolean("helmet_reveal.enabled", true);
        int helmetRevealDuration = getConfig().getInt("helmet_reveal.duration", 5);

        this.damageListener = new PlayerListener(hatManager, this, helmetRevealEnabled, helmetRevealDuration);

        ProtocolManager protocolManager = ProtocolLibrary.getProtocolManager();
        this.packetListener = new HatPacketListener(this, hatManager, damageListener);
        protocolManager.addPacketListener(packetListener);

        HatCommand hatCommand = new HatCommand(hatRegistry, hatManager, messagesConfig, this);
        getCommand("hat").setExecutor(hatCommand);
        getCommand("hat").setTabCompleter(hatCommand);

        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new EquipmentChangeListener(hatManager, this), this);
        getServer().getPluginManager().registerEvents(damageListener, this);

        this.resyncTask = getServer().getGlobalRegionScheduler().runAtFixedRate(this, (task) -> {
            resyncAllHats();
        }, 100L, 100L);

        log.info("CosmeticsWizard enabled successfully!");
    }

    @Override
    public void onDisable() {
        if (resyncTask != null) {
            resyncTask.cancel();
        }

        if (packetListener != null) {
            ProtocolManager protocolManager = ProtocolLibrary.getProtocolManager();
            protocolManager.removePacketListener(packetListener);
        }

        if (hatManager != null) {
            hatManager.save();
            hatManager.clearAll();
        }
        log.info("CosmeticsWizard disabled!");
    }

    public void resyncAllHats() {
        for (Player player : getServer().getOnlinePlayers()) {
            if (hatManager.hasHatEquipped(player)) {
                sendEquipmentUpdate(player);
            }
        }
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
            log.error("Error sending equipment update for {}", player.getName(), e);
        }
    }
}

