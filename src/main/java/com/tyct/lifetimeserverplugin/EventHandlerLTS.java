package com.tyct.lifetimeserverplugin;

import com.tyct.lifetimeserverplugin.manager.FreezeManager;
import com.tyct.lifetimeserverplugin.manager.AnvilRepairManager;
import com.tyct.lifetimeserverplugin.manager.ComposterNuuhManager;
import com.tyct.lifetimeserverplugin.manager.CustomChatManager;
import com.tyct.lifetimeserverplugin.manager.ScaleManager;
import com.tyct.lifetimeserverplugin.manager.ServerLockManager;
import com.tyct.lifetimeserverplugin.utils.ActionbarHandler;
import com.tyct.lifetimeserverplugin.utils.PlayerJLLogger;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import io.papermc.paper.event.player.AsyncChatEvent;

public class EventHandlerLTS implements Listener {

    private final JavaPlugin plugin;

    private final FreezeManager freezeManager;
    private final ServerLockManager lockManager;
    private final PlayerJLLogger jlLogger;
    private final ScaleManager scaleManager;
    private final AnvilRepairManager anvilRepairManager;
    private final CustomChatManager customChatManager;
    private final ComposterNuuhManager composterNuuhManager;
    private final ActionbarHandler actionbarHandler;

    public EventHandlerLTS(
            JavaPlugin plugin,
            FreezeManager freezeManager,
            ServerLockManager lockManager,
            PlayerJLLogger jlLogger,
            ScaleManager scaleManager,
            AnvilRepairManager anvilRepairManager,
            CustomChatManager customChatManager,
            ComposterNuuhManager composterNuuhManager,
            ActionbarHandler actionbarHandler) {
        this.plugin = plugin;
        this.freezeManager = freezeManager;
        this.lockManager = lockManager;
        this.jlLogger = jlLogger;
        this.scaleManager = scaleManager;
        this.anvilRepairManager = anvilRepairManager;
        this.customChatManager = customChatManager;
        this.composterNuuhManager = composterNuuhManager;
        this.actionbarHandler = actionbarHandler;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        anvilRepairManager.onPlayerInteract(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerConsume(PlayerItemConsumeEvent event) {
        composterNuuhManager.onPlayerConsume(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onChat(AsyncChatEvent event) {
        customChatManager.onChat(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        customChatManager.onCommandPreprocess(event);
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        
        // Handle Freeze Command movement restriction
        if (freezeManager.isFrozen(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }
        
    @EventHandler
    public void onPlayerLogin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        scaleManager.restoreScale(player);
        customChatManager.onJoin(event);
        jlLogger.logJoin(player.getName());

        String silentJoinPath = "silent_join." + player.getUniqueId();
        if (plugin.getConfig().getBoolean(silentJoinPath, false)) {
            event.joinMessage(null);
            plugin.getConfig().set(silentJoinPath, null);
            plugin.saveConfig();
        }

        if (!lockManager.isLocked()) {
            return;
        }

        if (!player.hasPermission("lts.lockserver.bypass")) {
            event.joinMessage(null);

            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    String message = ((LifetimeServer) plugin).getLanguage()
                            .getString("messages.server-lock.join-kick",
                                    "&cThe server is currently locked. Try again later.");
                    player.kick(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
                            .legacyAmpersand().deserialize(message));
                }
            }, 1L);
        }
    }

    @EventHandler
    public void onPlayerLQuit(PlayerQuitEvent event) {
        customChatManager.onQuit(event);
        actionbarHandler.onPlayerQuit(event);

        String reasonName = "Leave";
        
        // Paper's built-in quit reason mapping
        PlayerQuitEvent.QuitReason reason = event.getReason();
        if (reason != null) {
            switch (reason) {
                case TIMED_OUT:
                    reasonName = "TimeOut";
                    break;
                case ERRONEOUS_STATE:
                    reasonName = "Error";
                    break;
                case KICKED:
                    reasonName = "Kick";
                    break;
                case DISCONNECTED:
                default:
                    reasonName = "Leave / Disconnected";
                    break;
            }
        }
        
        jlLogger.logLeave(event.getPlayer().getName(), reasonName);
    }
}