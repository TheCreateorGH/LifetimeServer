package com.tyct.lifetimeserverplugin.manager;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.FoodProperties;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.NamespacedKey;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public final class ComposterNuuhManager implements Listener {
    private static final Set<Material> GRASS_ITEMS = EnumSet.of(
            Material.SHORT_GRASS, Material.TALL_GRASS, Material.FERN, Material.LARGE_FERN);
    private static final LegacyComponentSerializer LEGACY_SERIALIZER =
            LegacyComponentSerializer.legacyAmpersand();

    private final JavaPlugin plugin;
    private final NamespacedKey weedKey;
    private BukkitTask scanTask;
    private boolean enabled;
    private int scanIntervalTicks;
    private String itemName;
    private int foodAmount;
    private float saturation;
    private int effectDurationTicks;
    private int effectAmplifier;
    private boolean particlesEnabled;
    private boolean soundsEnabled;
    private double consumeSoundVolume;
    private double consumeSoundPitch;
    private float consumeDurationSeconds;

    public ComposterNuuhManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.weedKey = new NamespacedKey(plugin, "composter_nuuh");
        reloadConfiguration();
    }

    public void reloadConfiguration() {
        ConfigurationSection config = plugin.getConfig().getConfigurationSection("composter-nuuh");
        if (config == null) {
            config = plugin.getConfig().createSection("composter-nuuh");
        }

        enabled = config.getBoolean("enabled", true);
        scanIntervalTicks = Math.max(1, config.getInt("scan-interval-ticks", 2));
        itemName = config.getString("item-name", "&r&lWeed");
        foodAmount = Math.max(0, config.getInt("food-amount", 2));
        saturation = Math.max(0, (float) config.getDouble("saturation", 1.0));
        effectDurationTicks = Math.max(1, config.getInt("effect-duration-seconds", 10)) * 20;
        effectAmplifier = Math.max(0, config.getInt("effect-amplifier", 1));
        particlesEnabled = config.getBoolean("particles-enabled", true);
        soundsEnabled = config.getBoolean("sounds-enabled", true);
        consumeSoundVolume = Math.max(0, config.getDouble("consume-sound-volume", 1.0));
        consumeSoundPitch = Math.max(0, config.getDouble("consume-sound-pitch", 1.2));
        consumeDurationSeconds = Math.max(0.05f,
                (float) config.getDouble("consume-duration-seconds", 0.8));

        restartScanTask();
    }

    private void restartScanTask() {
        if (scanTask != null) {
            scanTask.cancel();
            scanTask = null;
        }
        if (enabled) {
            scanTask = Bukkit.getScheduler().runTaskTimer(
                    plugin, this::renameDroppedGrass, 0L, scanIntervalTicks);
        }
    }

    private void renameDroppedGrass() {
        for (World world : Bukkit.getWorlds()) {
            for (Item droppedItem : world.getEntitiesByClass(Item.class)) {
                ItemStack stack = droppedItem.getItemStack();
                if (GRASS_ITEMS.contains(stack.getType()) && isInComposter(droppedItem)) {
                    markAsWeed(stack);
                    droppedItem.setItemStack(stack);
                }
            }
        }
    }

    private boolean isInComposter(Item droppedItem) {
        Block itemBlock = droppedItem.getLocation().getBlock();
        return itemBlock.getType() == Material.COMPOSTER
                || itemBlock.getRelative(0, -1, 0).getType() == Material.COMPOSTER;
    }

    private void markAsWeed(ItemStack stack) {
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return;
        }
        meta.displayName(LEGACY_SERIALIZER.deserialize(itemName));
        meta.getPersistentDataContainer().set(weedKey, PersistentDataType.BYTE, (byte) 1);
        stack.setItemMeta(meta);
        applyFoodComponents(stack);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerConsume(PlayerItemConsumeEvent event) {
        if (!enabled || !isWeed(event.getItem())) {
            return;
        }

        Player player = event.getPlayer();
        applyEffects(player);

        if (particlesEnabled) {
            player.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, player.getLocation(), 1);
            player.getWorld().spawnParticle(Particle.ENCHANT, player.getLocation(), 1);
        }
        if (soundsEnabled) {
            player.playSound(player.getLocation(), Sound.ENTITY_GENERIC_EAT,
                    (float) consumeSoundVolume, (float) consumeSoundPitch);
            player.playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE,
                    0.7f, 1.6f);
        }
    }

    private void applyFoodComponents(ItemStack stack) {
        float saturationModifier = saturation / Math.max(1, foodAmount * 2);
        stack.setData(DataComponentTypes.FOOD, FoodProperties.food()
                .nutrition(foodAmount)
                .saturation(saturationModifier)
                .canAlwaysEat(false)
                .build());
        stack.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable()
                .consumeSeconds(consumeDurationSeconds)
                .animation(ItemUseAnimation.EAT)
                .sound(Key.key("minecraft:entity.generic.eat"))
                .hasConsumeParticles(false)
                .build());
    }

    private boolean isWeed(ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return false;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return false;
        }
        Byte marked = meta.getPersistentDataContainer().get(weedKey, PersistentDataType.BYTE);
        return marked != null || LEGACY_SERIALIZER.deserialize(itemName).equals(meta.displayName());
    }

    private void applyEffects(Player player) {
        List<PotionEffectType> effects = List.of(
                PotionEffectType.STRENGTH,
                PotionEffectType.SPEED,
                PotionEffectType.REGENERATION,
                PotionEffectType.HASTE,
                PotionEffectType.WEAKNESS,
                PotionEffectType.NAUSEA);
        for (PotionEffectType effect : effects) {
            player.addPotionEffect(new PotionEffect(effect, effectDurationTicks, effectAmplifier));
        }
    }

    public void close() {
        if (scanTask != null) {
            scanTask.cancel();
            scanTask = null;
        }
    }
}
