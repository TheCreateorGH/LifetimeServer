package com.tyct.lifetimeserverplugin.manager;

import java.io.File;
import java.time.Duration;
import java.util.HashMap;

import com.tyct.lifetimeserverplugin.utils.ActionbarHandler;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.projectiles.ProjectileSource;

import com.tyct.lifetimeserverplugin.utils.MessageSender;

public class PvpManager {
    private final File pvpFile;
    private final FileConfiguration pvpConfig;
    final JavaPlugin plugin;
    private final MessageSender ms = new MessageSender();
    private static final String PVP_CONFIG_PATH = "pvp-settings.yml";
    private final Duration dsdp = Duration.ofSeconds(4);   // dsdp --> Duration Standard Display Time
    private final ActionbarHandler ac;

    public PvpManager(JavaPlugin plugin, ActionbarHandler ac) {
        this.plugin = plugin;
        this.pvpFile = new File(plugin.getDataFolder(), PVP_CONFIG_PATH);
        this.pvpConfig = YamlConfiguration.loadConfiguration(pvpFile);
        this.ac = ac;
    }

    private void saveConfig() {
        try {
            pvpConfig.save(pvpFile);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void pvpDisable(Player p) {
        if (isPvpEnabled(p)) {
            pvpConfig.set("pvp." + p.getUniqueId().toString(), false);
            saveConfig();
            ac.showComponent(p, ms.component(p, "pvp.disable", "&cPvP is now disabled for you. Use &e/pvp on &cto opt in.", new HashMap<>()), 1, dsdp, false);
        }
    }
    
    public void pvpEnable(Player p) {
        if (!isPvpEnabled(p)) {
            pvpConfig.set("pvp." + p.getUniqueId().toString(), true);
            saveConfig();
            ac.showComponent(p, ms.component(p, "pvp.enable", "&aPvP is now enabled for you. Use &e/pvp off &cto opt out.", new HashMap<>()), 1, dsdp, false);
        }
    }
    
    public boolean isPvpEnabled(Player p) {
        return pvpConfig.getBoolean("pvp." + p.getUniqueId().toString(), false);
    }

    public void onDamage(EntityDamageEvent event) {
        Entity defender = event.getEntity();
        Entity attacker = resolveAttacker(event);

        if (attacker instanceof Player attackerPlayer && defender instanceof Player defenderPlayer) {
            boolean attackerPvpEnabled = isPvpEnabled(attackerPlayer);
            boolean defenderPvpEnabled = isPvpEnabled(defenderPlayer);

            if (!attackerPvpEnabled && !defenderPvpEnabled) {
                event.setCancelled(true);
                ac.showComponent(attackerPlayer, ms.component(attackerPlayer, "pvp.both-disabled", "&cBoth&f players need to have&c&o opted in&r&f to PvP, to damage each other.", new HashMap<>()), 1, dsdp, false);
            } else if (!attackerPvpEnabled) {
                event.setCancelled(true);
                ac.showComponent(attackerPlayer, ms.component(attackerPlayer, "pvp.attacker-disabled", "&cYou need to have&c&o opted in&r&f to PvP, to damage other players.", new HashMap<>()), 1, dsdp, false);
            } else if (!defenderPvpEnabled) {
                event.setCancelled(true);
                ac.showComponent(attackerPlayer, ms.component(attackerPlayer, "pvp.defender-disabled", "&cThe other player needs to have&c&o opted in&r&f to PvP, to be able to get damaged by you.", new HashMap<>()), 1, dsdp, false);
            }
        }
    }

    private Entity resolveAttacker(EntityDamageEvent event) {
        if (!(event instanceof EntityDamageByEntityEvent byEntity)) {
            return null;
        }

        Entity damager = byEntity.getDamager();

        if (damager instanceof Projectile projectile) {
            ProjectileSource source = projectile.getShooter();
            return (source instanceof Entity entity) ? entity : null;
        }

        if (damager instanceof TNTPrimed tnt) {
            return tnt.getSource();
        }

        return damager;
    }
}
