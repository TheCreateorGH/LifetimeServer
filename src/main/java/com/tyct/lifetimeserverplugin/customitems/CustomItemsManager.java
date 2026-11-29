package com.tyct.lifetimeserverplugin.customitems;

import com.tyct.lifetimeserverplugin.manager.RestrictionsManager;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

public final class CustomItemsManager implements AutoCloseable {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private final JavaPlugin plugin;
    private final CustomItemsConfig config;
    private final CustomItemFactory factory;
    private final RestrictionsManager restrictions;
    private final BukkitTask scanTask;
    private final Map<UUID, Long> stormbreakerUsedAt = new HashMap<>();
    private final Map<UUID, UUID> stormbreakerProjectiles = new HashMap<>();
    private final Map<UUID, Location> stormbreakerBlasts = new HashMap<>();
    private final Map<UUID, Long> sniperUsedAt = new HashMap<>();
    private final Set<UUID> sniperReady = new HashSet<>();
    private final Map<UUID, Location> arrowLaunches = new HashMap<>();
    private final Map<UUID, UUID> arrowShooters = new HashMap<>();
    private final Map<UUID, Long> waystoneCooldowns = new HashMap<>();

    public CustomItemsManager(JavaPlugin plugin, CustomItemsConfig config, CustomItemFactory factory,
                               RestrictionsManager restrictions) {
        this.plugin = plugin;
        this.config = config;
        this.factory = factory;
        this.restrictions = restrictions;
        this.scanTask = Bukkit.getScheduler().runTaskTimer(plugin, this::scan, 0L, 2L);
    }

    public CustomItemFactory factory() {
        return factory;
    }

    public CustomItemsConfig config() {
        return config;
    }

    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        ItemStack held = event.getItem();
        if (held == null) {
            return;
        }
        CustomItemType type = factory.type(held);
        if (type == CustomItemType.MAGNET) {
            // Placing Magnet items is handled by BlockPlaceEvent.
        }
        if (type == CustomItemType.STORMBREAKER) {
            if (event.getAction().name().startsWith("RIGHT")) {
                event.setCancelled(true);
                useStormbreaker(player);
            }
        }
        if (type == CustomItemType.ALMOST_SNIPER) {
            if (event.getAction().name().startsWith("RIGHT")) {
                event.setCancelled(true);
                useAlmostSniper(player, held);
            }
        }
        if (type == CustomItemType.HARVEST_HOE) {
            if (event.getAction().name().startsWith("RIGHT")
                    && player.isSneaking()
                    && event.getClickedBlock() != null
                    && isHarvestCrop(event.getClickedBlock())) {
                event.setCancelled(true);
                areaHarvest(player, event.getClickedBlock(), held);
            }
        }
        if (type == CustomItemType.AMETHYST_WAYSTONE) {
            if (event.getAction().name().startsWith("RIGHT")) {
                event.setCancelled(true);
                useWaystone(player, held, event.getClickedBlock());
            }
        }
    }

    public void onBlockPlace(BlockPlaceEvent event) {
        if (factory.type(event.getItemInHand()) == CustomItemType.MAGNET) {
            event.setCancelled(true);
            send(event.getPlayer(), "&8[&bMagnet&8] &cThe Magnet cannot be placed.");
        }
    }

    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        ItemStack held = player.getInventory().getItemInMainHand();
        if (factory.type(held) != CustomItemType.HARVEST_HOE) {
            return;
        }
        Block block = event.getBlock();
        if (!isMatureCrop(block)) {
            return;
        }
        event.setCancelled(true);
        Material seed = seedFor(block.getType());
        boolean hadSeed = seed != null && player.getInventory().contains(seed);
        harvestCrop(block, player, hadSeed);
        damageHeldHoe(player, 1);
        if (hadSeed) {
            send(player, "&8[&aHarvest Hoe&8] &7Crop harvested and replanted.");
        } else {
            send(player, "&8[&aHarvest Hoe&8] &7Crop harvested. &cNo matching seed to replant it.");
        }
    }

    public void onEnchant(EnchantItemEvent event) {
        if (factory.type(event.getItem()) == CustomItemType.HARVEST_HOE) {
            event.setCancelled(true);
            send(event.getEnchanter(),
                    "&8[&aHarvest Hoe&8] &cThis hoe cannot be enchanted.");
        }
    }

    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        Projectile projectile = event.getEntity();
        if (!(projectile.getShooter() instanceof Player shooter)) {
            return;
        }
        if (projectile instanceof Arrow && sniperReady.remove(shooter.getUniqueId())) {
            projectile.setGravity(false);
            arrowLaunches.put(projectile.getUniqueId(), projectile.getLocation().clone());
            arrowShooters.put(projectile.getUniqueId(), shooter.getUniqueId());
        }
    }

    public void onProjectileHit(ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();
        if (projectile instanceof Snowball snowball
                && snowball.getShooter() instanceof Player shooter) {
            UUID shooterId = shooter.getUniqueId();
            UUID token = stormbreakerProjectiles.remove(shooterId);
            if (token != null && token.equals(snowball.getUniqueId())) {
                Location blast = snowball.getLocation().clone();
                stormbreakerBlasts.put(shooterId, blast);
                blast.getWorld().createExplosion(blast, 4.0F, false, false);
                for (Entity entity : blast.getWorld().getNearbyEntities(
                        blast, config.stormbreakerBlastRadius(),
                        config.stormbreakerBlastRadius(), config.stormbreakerBlastRadius())) {
                    if (entity instanceof LivingEntity living && !(entity instanceof Player)) {
                        living.damage(config.stormbreakerBlastDamage());
                    }
                }
                blast.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, blast, 20, 0.8, 0.8, 0.8, 0.1);
                blast.getWorld().spawnParticle(Particle.ENCHANT, blast, 20, 0.8, 0.8, 0.8, 0.1);
                blast.getWorld().playSound(blast, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.5F, 1.0F);
                blast.getWorld().playSound(blast, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1.2F, 1.2F);
                UUID delayedShocker = shooterId;
                Bukkit.getScheduler().runTaskLater(plugin,
                        () -> stormbreakerBlasts.remove(delayedShocker), 40L);
            }
        }
        if (projectile instanceof Arrow) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                arrowLaunches.remove(projectile.getUniqueId());
                arrowShooters.remove(projectile.getUniqueId());
            }, 1L);
        }
    }

    public void onEntityDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Arrow arrow)) {
            return;
        }
        Location launch = arrowLaunches.remove(arrow.getUniqueId());
        UUID shooterId = arrowShooters.remove(arrow.getUniqueId());
        if (launch == null || shooterId == null) {
            return;
        }
        event.setCancelled(true);
        if (event.getEntity().getUniqueId().equals(shooterId)) {
            return;
        }
        double damage = Math.max(1.0,
                launch.distance(event.getEntity().getLocation()) * config.sniperDamagePerBlock());
        if (event.getEntity() instanceof Player victim) {
            if (restrictions.mode() != RestrictionsManager.Mode.UNRESTRICTED) {
                sendActionBar(victim,
                        "&cPlayer damage is disabled while protection is active.");
                return;
            }
            sendActionBar(victim, "&cPvP cannot start because you have not opted in.");
            victim.getWorld().playSound(victim.getLocation(),
                    Sound.ENTITY_ARROW_HIT_PLAYER, 0.8F, 1.0F);
            return;
        }
        if (event.getEntity() instanceof LivingEntity living) {
            double remaining = Math.max(0.0, living.getHealth() - damage);
            living.setHealth(remaining);
            living.getWorld().playSound(living.getLocation(),
                    Sound.ENTITY_ARROW_HIT_PLAYER, 0.8F, 1.0F);
        }
    }

    public void onEntityDamageEvent(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || !event.getCause().name().contains("EXPLOSION")) {
            return;
        }
        for (Location blast : stormbreakerBlasts.values()) {
            if (blast.getWorld().equals(player.getWorld())
                    && blast.distance(player.getLocation()) < config.stormbreakerBlastRadius() + 1.0) {
                event.setCancelled(true);
                return;
            }
        }
    }

    public void onEntityExplode(EntityExplodeEvent event) {
        // Stormbreaker explosions are created without block damage, so no additional handling is needed.
    }

    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        stormbreakerUsedAt.remove(id);
        stormbreakerProjectiles.remove(id);
        sniperUsedAt.remove(id);
        sniperReady.remove(id);
    }

    public void onInventoryClick(InventoryClickEvent event) {
    }

    public void onInventoryDrag(InventoryDragEvent event) {
    }

    private void scan() {
        magnetScan();
        craftingScan();
    }

    private void magnetScan() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!hasInHand(player, CustomItemType.MAGNET)) {
                continue;
            }
            for (Item item : player.getWorld().getEntitiesByClass(Item.class)) {
                Location itemLocation = item.getLocation();
                double distance = itemLocation.distance(player.getLocation());
                if (distance >= config.magnetRange() || distance <= 1.0) {
                    continue;
                }
                Vector pull = player.getLocation().toVector().subtract(itemLocation.toVector()).normalize();
                item.setVelocity(pull.multiply(0.45));
            }
        }
    }

    private void craftingScan() {
        for (World world : Bukkit.getWorlds()) {
            Collection<Item> items = world.getEntitiesByClass(Item.class);
            for (Item item : items) {
                ItemStack stack = item.getItemStack();
                craftMagnetPart(item, stack, items);
                craftMagnet(item, stack, items);
                craftStormbreaker(item, stack, items);
                craftAlmostSniper(item, stack, items);
                craftHarvestHoe(item, stack, items);
                craftWaystone(item, stack, items);
            }
        }
    }

    private void craftMagnetPart(Item first, ItemStack firstStack, Collection<Item> items) {
        if (firstStack.getType() != Material.IRON_BLOCK || firstStack.getAmount() != 64
                || !hasNearbyBlock(first.getLocation(), 1, Material.ENCHANTING_TABLE)) {
            return;
        }
        Item copper = findNearby(items, first, 1.5,
                stack -> stack.getType() == Material.COPPER_INGOT && stack.getAmount() == 16);
        if (copper == null) {
            return;
        }
        consume(first);
        consume(copper);
        Location location = first.getLocation();
        worldDrop(location, factory.magnetPart());
        location.getWorld().spawnParticle(Particle.ENCHANT, location, 20, 0.5, 0.5, 0.5, 0.1);
        location.getWorld().playSound(location, Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1.0F, 1.4F);
    }

    private void craftMagnet(Item first, ItemStack firstStack, Collection<Item> items) {
        if (factory.type(firstStack) != CustomItemType.MAGNET_PART
                || !hasNearbyAnvil(first.getLocation(), 1)) {
            return;
        }
        Item second = findNearby(items, first, 1.5,
                stack -> factory.type(stack) == CustomItemType.MAGNET_PART);
        if (second == null) {
            return;
        }
        Location location = first.getLocation();
        damageAnvil(location.getBlock().getRelative(0, -1, 0));
        consume(first);
        consume(second);
        worldDrop(location, factory.magnet());
        location.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, location, 20, 0.5, 0.5, 0.5, 0.1);
        location.getWorld().spawnParticle(Particle.ENCHANT, location, 20, 0.5, 0.5, 0.5, 0.1);
        location.getWorld().playSound(location, Sound.BLOCK_ANVIL_USE, 1.0F, 0.8F);
    }

    private void craftStormbreaker(Item mace, ItemStack maceStack, Collection<Item> items) {
        if (maceStack.getType() != Material.MACE
                || maceStack.getAmount() != 1
                || factory.type(maceStack) != null
                || !hasNearbyBlock(mace.getLocation(), 1, Material.ANVIL)) {
            return;
        }
        Item star = findNearby(items, mace, 1.5,
                stack -> stack.getType() == Material.NETHER_STAR && stack.getAmount() == 1);
        Item rods = findNearby(items, mace, 1.5,
                stack -> stack.getType() == Material.LIGHTNING_ROD && stack.getAmount() == 4);
        if (star == null || rods == null) {
            return;
        }
        Location location = mace.getLocation();
        damageAnvil(location.getBlock().getRelative(0, -1, 0));
        consume(mace);
        consume(star);
        consume(rods);
        worldDrop(location, factory.stormbreaker());
        location.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, location, 20, 0.5, 0.5, 0.5, 0.1);
        location.getWorld().spawnParticle(Particle.ENCHANT, location, 20, 0.5, 0.5, 0.5, 0.1);
        location.getWorld().playSound(location, Sound.BLOCK_ANVIL_USE, 1.0F, 1.2F);
    }

    private void craftAlmostSniper(Item bow, ItemStack bowStack, Collection<Item> items) {
        if (bowStack.getType() != Material.BOW
                || bowStack.getAmount() != 1
                || factory.type(bowStack) != null
                || !hasNearbyAnvil(bow.getLocation(), 2)) {
            return;
        }
        Item echo = findNearby(items, bow, 2,
                stack -> stack.getType() == Material.ECHO_SHARD && stack.getAmount() == 1);
        Item prismarine = findNearby(items, bow, 2,
                stack -> stack.getType() == Material.PRISMARINE_SHARD && stack.getAmount() == 4);
        if (echo == null || prismarine == null) {
            return;
        }
        Location location = bow.getLocation();
        Block anvil = findNearbyAnvil(location, 2);
        if (anvil == null) {
            return;
        }
        damageAnvil(anvil);
        consume(bow);
        consume(echo);
        consume(prismarine);
        worldDrop(location, factory.almostSniper());
        location.getWorld().spawnParticle(Particle.ENCHANT, location, 20, 0.5, 0.5, 0.5, 0.1);
        location.getWorld().playSound(location, Sound.BLOCK_ANVIL_USE, 1.0F, 1.4F);
    }

    private void craftHarvestHoe(Item hoe, ItemStack hoeStack, Collection<Item> items) {
        if (hoeStack.getType() != Material.NETHERITE_HOE
                || hoeStack.getAmount() != 1
                || factory.type(hoeStack) != null
                || !hasNearbyBlock(hoe.getLocation(), 1, Material.ANVIL)) {
            return;
        }
        Item diamond = findNearby(items, hoe, 1.5,
                stack -> stack.getType() == Material.DIAMOND && stack.getAmount() == 4);
        Item gold = findNearby(items, hoe, 1.5,
                stack -> stack.getType() == Material.GOLD_BLOCK && stack.getAmount() == 2);
        if (diamond == null || gold == null) {
            return;
        }
        Location location = hoe.getLocation();
        damageAnvil(location.getBlock().getRelative(0, -1, 0));
        consume(hoe);
        consume(diamond);
        consume(gold);
        worldDrop(location, factory.harvestHoe());
        location.getWorld().spawnParticle(Particle.ENCHANT, location, 20, 0.5, 0.5, 0.5, 0.1);
        location.getWorld().playSound(location, Sound.BLOCK_ANVIL_USE, 1.0F, 1.2F);
    }

    private void craftWaystone(Item shard, ItemStack shardStack, Collection<Item> items) {
        if (shardStack.getType() != Material.AMETHYST_SHARD
                || shardStack.getAmount() != 1
                || factory.type(shardStack) != null
                || !hasNearbyBlock(shard.getLocation(), 1, Material.ENCHANTING_TABLE)) {
            return;
        }
        Item pearl = findNearby(items, shard, 1.5,
                stack -> stack.getType() == Material.ENDER_PEARL && stack.getAmount() == 1);
        Item chorus = findNearby(items, shard, 1.5,
                stack -> stack.getType() == Material.CHORUS_FRUIT && stack.getAmount() == 1);
        if (pearl == null || chorus == null) {
            return;
        }
        Location location = shard.getLocation();
        consume(shard);
        consume(pearl);
        consume(chorus);
        worldDrop(location, factory.amethystWaystone());
        location.getWorld().spawnParticle(Particle.ENCHANT, location, 20, 0.5, 0.5, 0.5, 0.1);
        location.getWorld().playSound(location, Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1.0F, 1.2F);
    }

    private void useStormbreaker(Player player) {
        if (restrictions.mode() == RestrictionsManager.Mode.HIGH
                || restrictions.mode() == RestrictionsManager.Mode.ISOLATED
                || restrictions.mode() == RestrictionsManager.Mode.EMERGENCY) {
            sendActionBar(player, "&cStormbreaker is disabled while server protection is active.");
            return;
        }
        long now = System.currentTimeMillis();
        Long last = stormbreakerUsedAt.get(player.getUniqueId());
        if (last != null
                && now - last < config.stormbreakerCooldownSeconds() * 1000L) {
            sendActionBar(player, "&bStormbreaker &7is on cooldown.");
            return;
        }
        Snowball projectile = player.launchProjectile(Snowball.class);
        projectile.setVelocity(player.getLocation().getDirection().normalize().multiply(2.0));
        UUID token = projectile.getUniqueId();
        stormbreakerProjectiles.put(player.getUniqueId(), token);
        stormbreakerUsedAt.put(player.getUniqueId(), now);
        player.getWorld().playSound(player.getLocation(),
                Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.8F, 1.6F);
        sendActionBar(player, "&bStormbreaker &7launched a lightning bolt.");
        UUID playerId = player.getUniqueId();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (stormbreakerProjectiles.get(playerId) != null
                    && stormbreakerProjectiles.get(playerId).equals(token)) {
                stormbreakerProjectiles.remove(playerId);
            }
        }, 200L);
    }

    private void useAlmostSniper(Player player, ItemStack held) {
        if (restrictions.mode() != RestrictionsManager.Mode.UNRESTRICTED
                && restrictions.mode() != RestrictionsManager.Mode.LOW) {
            sendActionBar(player,
                    "&8[&bAlmost Sniper&8] &cThis bow is disabled while server protection is active.");
            return;
        }
        long now = System.currentTimeMillis();
        Long last = sniperUsedAt.get(player.getUniqueId());
        if (last != null
                && now - last < config.sniperCooldownSeconds() * 1000L) {
            sendActionBar(player, "&8[&bAlmost Sniper&8] &7The bow is on cooldown.");
            return;
        }
        sniperReady.add(player.getUniqueId());
        sniperUsedAt.put(player.getUniqueId(), now);
        Arrow arrow = player.launchProjectile(Arrow.class);
        arrow.setVelocity(player.getLocation().getDirection().normalize()
                .multiply(config.sniperProjectileSpeed()));
        player.getWorld().playSound(player.getLocation(),
                Sound.ENTITY_ARROW_SHOOT, 0.8F, 1.2F);
        damageHeldItem(player, held, 1);
    }

    private void areaHarvest(Player player, Block clicked, ItemStack held) {
        int harvested = 0;
        Location center = clicked.getLocation();
        int radius = config.harvestAreaRadius();
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    Block block = center.getWorld().getBlockAt(
                            center.getBlockX() + x,
                            center.getBlockY() + y,
                            center.getBlockZ() + z);
                    if (isMatureCrop(block) && harvestCrop(block, player, false)) {
                        harvested++;
                    }
                }
            }
        }
        if (harvested == 0) {
            sendActionBar(player, "&7No mature crops in range.");
            return;
        }
        damageHeldHoe(player, harvested);
        sendActionBar(player, "&7Harvested and replanted &f" + harvested + " &7crops.");
    }

    private boolean harvestCrop(Block block, Player player, boolean consumeSeed) {
        if (!isMatureCrop(block)) {
            return false;
        }
        Material seed = seedFor(block.getType());
        if (consumeSeed && seed != null) {
            if (player.getInventory().contains(seed)) {
                player.getInventory().removeItem(new ItemStack(seed, 1));
            } else {
                block.getWorld().dropItemNaturally(block.getLocation(), dropStack(block));
                block.setType(Material.AIR);
                return true;
            }
        }
        block.getWorld().dropItemNaturally(block.getLocation(), dropStack(block));
        if (block.getBlockData() instanceof Ageable ageable) {
            ageable.setAge(0);
            block.setBlockData(ageable);
        }
        return true;
    }

    private ItemStack dropStack(Block block) {
        return switch (block.getType()) {
            case WHEAT -> new ItemStack(Material.WHEAT);
            case CARROTS -> new ItemStack(Material.CARROT);
            case POTATOES -> new ItemStack(Material.POTATO);
            case BEETROOTS -> new ItemStack(Material.BEETROOT);
            case NETHER_WART -> new ItemStack(Material.NETHER_WART);
            default -> new ItemStack(Material.AIR);
        };
    }

    private void useWaystone(Player player, ItemStack held, Block clicked) {
        UUID id = factory.ensureWaystoneId(held) ? factory.waystoneId(held) : factory.waystoneId(held);
        if (id == null) {
            send(player, "&8[&5Waystone&8] &cThis waystone has no valid item ID. Craft a new one.");
            return;
        }
        if (clicked != null) {
            Location destination = config.waypoint(id);
            if (destination == null) {
                clicked.setType(Material.BUDDING_AMETHYST);
                clicked.getRelative(0, 1, 0).setType(Material.STRUCTURE_VOID);
                config.setWaypoint(id, clicked.getLocation());
                send(player, "&8[&5Waystone&8] &aWaystone bound to the new budding amethyst.");
                player.getWorld().playSound(clicked.getLocation(),
                        Sound.BLOCK_AMETHYST_BLOCK_PLACE, 1.0F, 1.2F);
                return;
            }
        }
        teleportWithHeldWaystone(player);
    }

    public void teleportWithHeldWaystone(Player player) {
        ItemStack held = player.getInventory().getItemInMainHand();
        if (factory.type(held) != CustomItemType.AMETHYST_WAYSTONE) {
            held = player.getInventory().getItemInOffHand();
        }
        if (factory.type(held) != CustomItemType.AMETHYST_WAYSTONE) {
            send(player, "&cYou must hold an Amethyst Waystone.");
            return;
        }
        UUID id = factory.waystoneId(held);
        if (id == null) {
            send(player, "&8[&5Waystone&8] &cThis waystone has no valid item ID. Craft a new one.");
            return;
        }
        Location destination = config.waypoint(id);
        if (destination == null) {
            send(player, "&eRight-click a block first to bind your waystone.");
            return;
        }
        if (destination.getBlock().getType() != Material.BUDDING_AMETHYST) {
            send(player, "&8[&5Waystone&8] &cYour budding amethyst is missing. Bind a new destination by clearing the old one with an admin.");
            return;
        }
        Location target = destination.clone().add(0, 1, 0);
        if (!isAirOrStructureVoid(target.getBlock())
                || !isAirOrStructureVoid(target.clone().add(0, 1, 0).getBlock())) {
            send(player, "&8[&5Waystone&8] &cThe destination is obstructed.");
            return;
        }
        Long cooldown = waystoneCooldowns.get(id);
        long now = System.currentTimeMillis();
        if (cooldown != null
                && now - cooldown < config.waystoneCooldownSeconds() * 1000L) {
            sendActionBar(player, "&8[&5Waystone&8] &7Waystone is on cooldown.");
            return;
        }
        boolean crossDimension = !player.getWorld().equals(target.getWorld());
        if (crossDimension && !config.waystoneCrossDimensionEnabled()) {
            send(player, "&8[&5Waystone&8] &cCross-dimensional travel is disabled.");
            return;
        }
        double distance = crossDimension ? 0.0 : player.getLocation().distance(target);
        if (!crossDimension && distance > config.waystoneMaxRange()) {
            int maxRange = config.waystoneMaxRange();
            int maxCost = waystoneCost(maxRange, false);
            send(player, "&8[&5Waystone&8] &cThat destination is " + (int) distance
                    + " blocks away, beyond the &e" + maxRange + " block &crange limit.");
            send(player, "&8[&5Waystone&8] &7At most, you could teleport "
                    + maxRange + " blocks for &e" + maxCost + " XP&7.");
            return;
        }
        int cost = waystoneCost(distance, crossDimension);
        int available = player.getTotalExperience();
        if (available < cost) {
            int maxDistance = crossDimension ? 0
                    : Math.max(0, (available - config.waystoneMinimumXp()) * config.waystoneBlocksPerXp());
            maxDistance = Math.min(maxDistance, config.waystoneMaxRange());
            send(player, "&8[&5Waystone&8] &cYou need &e" + cost + " XP &cto travel "
                    + Math.round(distance) + " blocks, but only have &e" + available + " XP&c.");
            send(player, "&8[&5Waystone&8] &7With your XP, you could travel about &e"
                    + maxDistance + " blocks &7at most.");
            return;
        }
        player.giveExp(-cost);
        player.teleport(target);
        waystoneCooldowns.put(id, now);
        player.getWorld().playSound(player.getLocation(),
                Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0F, 1.1F);
        send(player, "&8[&5Waystone&8] &aTeleported for &e" + cost + " XP&a.");
    }

    public void resetWaystone(Player player, UUID id) {
        config.removeWaypoint(id);
        waystoneCooldowns.remove(id);
        send(player, "&8[&5Waystone&8] &aReset the waypoint with ID &e"
                + id + "&a. Its holder must bind a new destination.");
    }

    public Set<UUID> waystoneIds() {
        return config.waypointIds();
    }

    public void sendPlayerWaystoneUsage(Player player) {
        send(player, "&7Right-click a block while holding the waystone to bind it, then right-click again to teleport.");
    }

    public void sendWaystoneResetUsage(Player player) {
        send(player, "&8[&5Waystone&8] &cUsage: &e/waystone reset <waystone UUID>");
    }

    public void sendWaystoneNoResetPermission(Player player) {
        send(player, "&8[&5Waystone&8] &cYou do not have permission to reset waypoints.");
    }

    private int waystoneCost(double distance, boolean crossDimension) {
        return CustomItemRules.waystoneCost(
                distance,
                crossDimension,
                config.waystoneBlocksPerXp(),
                config.waystoneMinimumXp(),
                config.waystoneMaximumXp(),
                config.waystoneCrossDimensionFee());
    }

    private boolean isAirOrStructureVoid(Block block) {
        return block.getType() == Material.AIR || block.getType() == Material.STRUCTURE_VOID;
    }

    private boolean isMatureCrop(Block block) {
        if (block.getBlockData() instanceof Ageable ageable) {
            int age = ageable.getAge();
            return block.getType() == Material.NETHER_WART ? age == 3 : age == 7;
        }
        return false;
    }

    private boolean isHarvestCrop(Block block) {
        return block.getType() == Material.WHEAT
                || block.getType() == Material.CARROTS
                || block.getType() == Material.POTATOES
                || block.getType() == Material.BEETROOTS
                || block.getType() == Material.NETHER_WART;
    }

    private Material seedFor(Material crop) {
        return switch (crop) {
            case WHEAT -> Material.WHEAT_SEEDS;
            case CARROTS -> Material.CARROT;
            case POTATOES -> Material.POTATO;
            case BEETROOTS -> Material.BEETROOT_SEEDS;
            case NETHER_WART -> Material.NETHER_WART;
            default -> null;
        };
    }

    private boolean hasInHand(Player player, CustomItemType type) {
        return factory.type(player.getInventory().getItemInMainHand()) == type
                || factory.type(player.getInventory().getItemInOffHand()) == type;
    }

    private void damageHeldHoe(Player player, int amount) {
        ItemStack held = player.getInventory().getItemInMainHand();
        damageHeldItem(player, held, amount);
    }

    private void damageHeldItem(Player player, ItemStack item, int amount) {
        if (item == null || !(item.getItemMeta() instanceof Damageable damageable)) {
            return;
        }
        damageable.setDamage(damageable.getDamage() + amount);
        item.setItemMeta(damageable);
    }

    private boolean hasNearbyBlock(Location location, int radius, Material material) {
        return findNearbyBlock(location, radius, material) != null;
    }

    private Block findNearbyBlock(Location location, int radius, Material material) {
        World world = location.getWorld();
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    Block block = world.getBlockAt(
                            location.getBlockX() + x,
                            location.getBlockY() + y,
                            location.getBlockZ() + z);
                    if (block.getType() == material) {
                        return block;
                    }
                }
            }
        }
        return null;
    }

    private boolean hasNearbyAnvil(Location location, int radius) {
        return findNearbyAnvil(location, radius) != null;
    }

    private Block findNearbyAnvil(Location location, int radius) {
        World world = location.getWorld();
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    Block block = world.getBlockAt(
                            location.getBlockX() + x,
                            location.getBlockY() + y,
                            location.getBlockZ() + z);
                    if (isAnvil(block.getType())) {
                        return block;
                    }
                }
            }
        }
        return null;
    }

    private boolean isAnvil(Material material) {
        return material == Material.ANVIL
                || material == Material.CHIPPED_ANVIL
                || material == Material.DAMAGED_ANVIL;
    }

    private void damageAnvil(Block block) {
        if (block.getType() == Material.ANVIL) {
            block.setType(Material.CHIPPED_ANVIL);
        } else if (block.getType() == Material.CHIPPED_ANVIL) {
            block.setType(Material.DAMAGED_ANVIL);
        } else if (block.getType() == Material.DAMAGED_ANVIL) {
            block.setType(Material.AIR);
        }
    }

    private Item findNearby(Collection<Item> items, Item origin, double radius,
                            java.util.function.Predicate<ItemStack> predicate) {
        for (Item item : items) {
            if (item.equals(origin) || item.getWorld() != origin.getWorld()) {
                continue;
            }
            if (item.getLocation().distance(origin.getLocation()) <= radius
                    && predicate.test(item.getItemStack())) {
                return item;
            }
        }
        return null;
    }

    private void consume(Item item) {
        item.remove();
    }

    private void worldDrop(Location location, ItemStack item) {
        location.getWorld().dropItemNaturally(location, item);
    }

    private void send(Player player, String text) {
        player.sendMessage(LEGACY.deserialize(text));
    }

    private void sendActionBar(Player player, String text) {
        player.sendActionBar(LEGACY.deserialize(text));
    }

    @Override
    public void close() {
        if (scanTask != null) {
            scanTask.cancel();
        }
    }
}
