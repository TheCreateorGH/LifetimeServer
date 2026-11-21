package com.tyct.lifetimeserverplugin.manager;

import com.tyct.lifetimeserverplugin.utils.ActionbarHandler;
import com.tyct.lifetimeserverplugin.utils.MessageSender;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

public final class RestrictionsManager implements AutoCloseable {
    public enum Mode {
        UNRESTRICTED("unrestricted"),
        LOW("low"),
        MEDIUM("medium"),
        HIGH("high"),
        ISOLATED("isolated"),
        EMERGENCY("emergency");

        private final String key;

        Mode(String key) {
            this.key = key;
        }

        public String key() {
            return key;
        }

        public static Mode parse(String value) {
            if (value == null) {
                return null;
            }
            for (Mode mode : values()) {
                if (mode.key.equalsIgnoreCase(value)) {
                    return mode;
                }
            }
            return null;
        }
    }

    private static final String CONFIG_PATH = "restrictions.mode";
    private static final String EMERGENCY_DISTANCE_CONFIG_PATH = "restrictions.emergency-distance";
    private static final double DEFAULT_EMERGENCY_DISTANCE = 10.0;
    private static final Duration ACTIONBAR_DURATION = Duration.ofSeconds(1);

    private final JavaPlugin plugin;
    private final MessageSender messages;
    private final ActionbarHandler actionbars;
    private final BukkitTask emergencyTask;
    private final Map<UUID, PreviousPosition> previousPositions = new HashMap<>();
    private Mode mode;
    private double emergencyDistance;

    private record PreviousPosition(String worldName, double x, double z) {
    }

    public RestrictionsManager(JavaPlugin plugin, ActionbarHandler actionbars) {
        this.plugin = Objects.requireNonNull(plugin);
        this.messages = new MessageSender();
        this.actionbars = Objects.requireNonNull(actionbars);
        this.mode = Mode.parse(plugin.getConfig().getString(CONFIG_PATH, Mode.UNRESTRICTED.key()));
        if (mode == null) {
            mode = Mode.UNRESTRICTED;
        }
        emergencyDistance = readEmergencyDistance();
        plugin.getConfig().set(CONFIG_PATH, mode.key());
        plugin.getConfig().set(EMERGENCY_DISTANCE_CONFIG_PATH, emergencyDistance);
        plugin.saveConfig();
        emergencyTask = plugin.getServer().getScheduler().runTaskTimer(
                plugin, this::enforceEmergencyDistance, 5L, 5L);
    }

    public Mode mode() {
        return mode;
    }

    public void setMode(Mode mode) {
        this.mode = Objects.requireNonNull(mode);
        plugin.getConfig().set(CONFIG_PATH, mode.key());
        plugin.saveConfig();
    }

    public void reloadConfiguration() {
        emergencyDistance = readEmergencyDistance();
    }

    private double readEmergencyDistance() {
        double configured = plugin.getConfig().getDouble(
                EMERGENCY_DISTANCE_CONFIG_PATH, DEFAULT_EMERGENCY_DISTANCE);
        return configured > 0.0 ? configured : DEFAULT_EMERGENCY_DISTANCE;
    }

    private String emergencyDistanceLabel() {
        return BigDecimal.valueOf(emergencyDistance)
                .stripTrailingZeros()
                .toPlainString();
    }

    public void onJoin(PlayerJoinEvent event) {
        Mode current = mode;
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (event.getPlayer().isOnline()) {
                messages.sendPath(event.getPlayer(), "restrictions.on-join." + current.key());
            }
        }, 2L);
    }

    public void onDamage(EntityDamageEvent event) {
        if (mode == Mode.UNRESTRICTED) {
            return;
        }
        if (event instanceof EntityDamageByEntityEvent byEntity
                && byEntity.getDamager() instanceof Player attacker
                && event.getEntity() instanceof Player) {
            event.setCancelled(true);
            deny(attacker, "attacking other players");
            return;
        }
        if (isExplosion(event.getCause())
                && mode != Mode.LOW) {
            event.setCancelled(true);
            if (event.getEntity() instanceof Player player) {
                deny(player, "explosion damage");
            }
            return;
        }
        if ((mode == Mode.ISOLATED || mode == Mode.EMERGENCY)
                && event.getEntity() instanceof Player player) {
            event.setCancelled(true);
            deny(player, "taking damage");
        }
    }

    public void onEntityExplode(EntityExplodeEvent event) {
        if (mode != Mode.UNRESTRICTED && mode != Mode.LOW) {
            event.setCancelled(true);
        }
    }

    public void onBlockExplode(BlockExplodeEvent event) {
        if (mode != Mode.UNRESTRICTED && mode != Mode.LOW) {
            event.setCancelled(true);
        }
    }

    public void onBlockIgnite(BlockIgniteEvent event) {
        if (mode != Mode.UNRESTRICTED && mode != Mode.LOW) {
            event.setCancelled(true);
        }
    }

    public void onInteract(PlayerInteractEvent event) {
        if (!hazardsRestricted() || event.getItem() == null) {
            return;
        }
        Material type = event.getItem().getType();
        String action = switch (type) {
            case LAVA_BUCKET -> "Lava placement";
            case END_CRYSTAL -> "End crystals";
            case POWDER_SNOW_BUCKET -> "Powder snow placement";
            case FLINT_AND_STEEL -> "Fire and flint";
            case WIND_CHARGE -> "Wind charges";
            default -> null;
        };
        if (action != null) {
            event.setCancelled(true);
            deny(event.getPlayer(), action);
        }
    }

    public void onPlace(BlockPlaceEvent event) {
        if (!hazardsRestricted()) {
            return;
        }
        String action = switch (event.getBlockPlaced().getType()) {
            case TNT -> "TNT placement";
            case POWDER_SNOW -> "Powder snow placement";
            case FIRE, SOUL_FIRE -> "Fire placement";
            default -> null;
        };
        if (action != null) {
            event.setCancelled(true);
            deny(event.getPlayer(), action);
        }
    }

    private boolean hazardsRestricted() {
        return mode == Mode.HIGH || mode == Mode.ISOLATED || mode == Mode.EMERGENCY;
    }

    private boolean isExplosion(EntityDamageEvent.DamageCause cause) {
        return cause == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION
                || cause == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION;
    }

    private void deny(Player player, String action) {
        actionbars.showComponent(player,
                messages.component(player, "restrictions.deny",
                        Map.of("action", action, "mode", mode.key())),
                30, ACTIONBAR_DURATION, true);
    }

    private void enforceEmergencyDistance() {
        if (mode != Mode.EMERGENCY) {
            return;
        }
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            PreviousPosition previous = previousPositions.get(player.getUniqueId());
            double playerX = player.getLocation().getX();
            double playerZ = player.getLocation().getZ();
            for (Player other : plugin.getServer().getOnlinePlayers()) {
                if (player == other || !player.getWorld().equals(other.getWorld())) {
                    continue;
                }
                double distance = player.getLocation().distance(other.getLocation());
                if (distance >= emergencyDistance) {
                    continue;
                }
                if (previous == null
                        || !previous.worldName().equals(player.getWorld().getName())
                        || !EmergencyDistancePolicy.isApproaching(
                        previous.x(), previous.z(), playerX, playerZ,
                        other.getLocation().getX(), other.getLocation().getZ())) {
                    continue;
                }
                Vector push = player.getLocation().toVector().subtract(other.getLocation().toVector());
                if (push.lengthSquared() == 0) {
                    push = new Vector(1, 0, 0);
                }
                push.normalize().multiply(1.5).setY(0.2);
                player.setVelocity(push);
                actionbars.showComponent(player,
                        messages.component(player, "restrictions.keep-distance",
                                Map.of("distance", emergencyDistanceLabel(), "mode", mode.key())),
                        30, ACTIONBAR_DURATION, true);
            }
        }
        previousPositions.keySet().retainAll(
                plugin.getServer().getOnlinePlayers().stream()
                        .map(Player::getUniqueId)
                        .collect(java.util.stream.Collectors.toSet()));
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            previousPositions.put(player.getUniqueId(),
                    new PreviousPosition(
                            player.getWorld().getName(),
                            player.getLocation().getX(),
                            player.getLocation().getZ()));
        }
    }

    @Override
    public void close() {
        emergencyTask.cancel();
    }
}
