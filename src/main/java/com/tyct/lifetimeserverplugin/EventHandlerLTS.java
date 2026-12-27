package com.tyct.lifetimeserverplugin;

import com.tyct.lifetimeserverplugin.manager.FreezeManager;
import com.tyct.lifetimeserverplugin.manager.AnvilRepairManager;
import com.tyct.lifetimeserverplugin.manager.ComposterNuuhManager;
import com.tyct.lifetimeserverplugin.manager.RestrictionsManager;
import com.tyct.lifetimeserverplugin.manager.NoSnowManager;
import com.tyct.lifetimeserverplugin.manager.PvpManager;
import com.tyct.lifetimeserverplugin.manager.CustomChatManager;
import com.tyct.lifetimeserverplugin.manager.DndManager;
import com.tyct.lifetimeserverplugin.manager.ScaleManager;
import com.tyct.lifetimeserverplugin.manager.ServerLockManager;
import com.tyct.lifetimeserverplugin.utils.ActionbarHandler;
import com.tyct.lifetimeserverplugin.utils.PlayerJLLogger;
import com.tyct.lifetimeserverplugin.utils.MessageSender;
import com.tyct.lifetimeserverplugin.audio.AudioSystemListener;
import com.tyct.lifetimeserverplugin.customitems.CustomItemsManager;
import com.tyct.lifetimeserverplugin.commands.CustomItemsCommand;
import com.tyct.lifetimeserverplugin.manager.FindBlockManager;
import com.tyct.lifetimeserverplugin.orewatch.OreWatchManager;
import com.tyct.lifetimeserverplugin.manager.NicknameManager;
import com.tyct.lifetimeserverplugin.manager.NameColorManager;
import com.tyct.lifetimeserverplugin.manager.GroupManager;
import com.tyct.lifetimeserverplugin.manager.NameColorMenu;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.EntityBlockFormEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

import io.papermc.paper.event.player.AsyncChatEvent;

public class EventHandlerLTS implements Listener {

    private final JavaPlugin plugin;

    private final FreezeManager freezeManager;
    private final ServerLockManager lockManager;
    private final PlayerJLLogger jlLogger;
    private final ScaleManager scaleManager;
    private final AnvilRepairManager anvilRepairManager;
    private final CustomChatManager customChatManager;
    private final DndManager dndManager;
    private final ComposterNuuhManager composterNuuhManager;
    private final ActionbarHandler actionbarHandler;
    private final MessageSender messages = new MessageSender();
    private final AudioSystemListener audioSystemListener;
    private final RestrictionsManager restrictionsManager;
    private final NoSnowManager noSnowManager;
    private final PvpManager pvpManager;
    private final CustomItemsManager customItemsManager;
    private final CustomItemsCommand customItemsCommand;
    private final FindBlockManager findBlockManager;
    private final OreWatchManager oreWatchManager;
    private final NicknameManager nicknameManager;
    private final NameColorManager nameColorManager;
    private final GroupManager groupManager;
    private final NameColorMenu nameColorMenu;

    public EventHandlerLTS(
            JavaPlugin plugin,
            FreezeManager freezeManager,
            ServerLockManager lockManager,
            PlayerJLLogger jlLogger,
            ScaleManager scaleManager,
            AnvilRepairManager anvilRepairManager,
            CustomChatManager customChatManager,
            DndManager dndManager,
            ComposterNuuhManager composterNuuhManager,
            ActionbarHandler actionbarHandler,
            AudioSystemListener audioSystemListener,
            RestrictionsManager restrictionsManager,
            NoSnowManager noSnowManager,
            CustomItemsManager customItemsManager,
            CustomItemsCommand customItemsCommand,
            FindBlockManager findBlockManager,
            OreWatchManager oreWatchManager,
            PvpManager pvpManager,
            NicknameManager nicknameManager,
            NameColorManager nameColorManager,
            GroupManager groupManager,
            NameColorMenu nameColorMenu) {
        this.plugin = plugin;
        this.freezeManager = freezeManager;
        this.lockManager = lockManager;
        this.jlLogger = jlLogger;
        this.scaleManager = scaleManager;
        this.anvilRepairManager = anvilRepairManager;
        this.customChatManager = customChatManager;
        this.dndManager = dndManager;
        this.composterNuuhManager = composterNuuhManager;
        this.actionbarHandler = actionbarHandler;
        this.audioSystemListener = audioSystemListener;
        this.restrictionsManager = restrictionsManager;
        this.noSnowManager = noSnowManager;
        this.customItemsManager = customItemsManager;
        this.customItemsCommand = customItemsCommand;
        this.findBlockManager = findBlockManager;
        this.oreWatchManager = oreWatchManager;
        this.pvpManager = pvpManager;
        this.nicknameManager = nicknameManager;
        this.nameColorManager = nameColorManager;
        this.groupManager = groupManager;
        this.nameColorMenu = nameColorMenu;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onNoSnowBlockForm(BlockFormEvent event) {
        if (event instanceof EntityBlockFormEvent
                || event.getNewState().getType() != Material.SNOW) {
            return;
        }
        if (noSnowManager.isBlocked(event.getBlock().getRelative(BlockFace.DOWN).getType())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        customItemsManager.onPlayerInteract(event);
        anvilRepairManager.onPlayerInteract(event);
        audioSystemListener.onInteract(event);
        restrictionsManager.onInteract(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onRestrictionsDamage(EntityDamageEvent event) {
        if (event instanceof EntityDamageByEntityEvent byEntity) {
            customItemsManager.onEntityDamage(byEntity);
        } else {
            customItemsManager.onEntityDamageEvent(event);
        }
        restrictionsManager.onDamage(event);
        pvpManager.onDamage(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onRestrictionsPlace(BlockPlaceEvent event) {
        customItemsManager.onBlockPlace(event);
        restrictionsManager.onPlace(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onRestrictionsIgnite(BlockIgniteEvent event) {
        restrictionsManager.onBlockIgnite(event);
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        customItemsManager.onBlockBreak(event);
        audioSystemListener.onBreak(event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOreWatchBlockPlace(BlockPlaceEvent event) {
        oreWatchManager.onBlockPlace(event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOreWatchBlockBreak(BlockBreakEvent event) {
        oreWatchManager.onBlockBreak(event);
    }

    @EventHandler
    public void onEntityExplode(EntityExplodeEvent event) {
        customItemsManager.onEntityExplode(event);
        audioSystemListener.onEntityExplode(event);
        restrictionsManager.onEntityExplode(event);
    }

    @EventHandler
    public void onBlockExplode(BlockExplodeEvent event) {
        audioSystemListener.onBlockExplode(event);
        restrictionsManager.onBlockExplode(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerConsume(PlayerItemConsumeEvent event) {
        composterNuuhManager.onPlayerConsume(event);
    }

    @EventHandler
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        customItemsManager.onProjectileLaunch(event);
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        customItemsManager.onProjectileHit(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onEnchant(EnchantItemEvent event) {
        customItemsManager.onEnchant(event);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        nameColorMenu.onClick(event);
        customItemsCommand.onInventoryClick(event);
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        nameColorMenu.onDrag(event);
        customItemsCommand.onInventoryDrag(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onChat(AsyncChatEvent event) {
        customChatManager.onChat(event);
        if (!event.isCancelled()) {
            dndManager.onChat(event);
        }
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
        dndManager.onJoin(event);
        restrictionsManager.onJoin(event);
        nicknameManager.onJoin(player);
        nameColorManager.onJoin(player);
        groupManager.onJoin(player);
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
                    player.kick(messages.component(player, "server-lock.join-kick",
                            "&cThe server is currently locked. Try again later.", java.util.Map.of()));
                }
            }, 1L);
        }
    }

    @EventHandler
    public void onPlayerLQuit(PlayerQuitEvent event) {
        findBlockManager.onPlayerQuit(event.getPlayer());
        customItemsManager.onPlayerQuit(event);
        customChatManager.onQuit(event);
        dndManager.onQuit(event);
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