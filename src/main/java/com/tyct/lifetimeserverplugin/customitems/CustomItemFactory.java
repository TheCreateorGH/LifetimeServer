package com.tyct.lifetimeserverplugin.customitems;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class CustomItemFactory {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private final NamespacedKey typeKey;
    private final NamespacedKey waystoneIdKey;
    private final CustomItemsConfig config;

    public CustomItemFactory(JavaPlugin plugin, CustomItemsConfig config) {
        this.typeKey = new NamespacedKey(plugin, "custom_item_type");
        this.waystoneIdKey = new NamespacedKey(plugin, "waystone_id");
        this.config = config;
    }

    public ItemStack magnetPart() {
        ItemStack item = new ItemStack(Material.AMETHYST_SHARD);
        setIdentity(item, CustomItemType.MAGNET_PART);
        setMeta(item, "&bMagnet Part",
                List.of("&7A charged piece of a magnet.", "&8Combine two parts on an anvil."));
        return item;
    }

    public ItemStack magnet() {
        ItemStack item = new ItemStack(Material.LODESTONE);
        setIdentity(item, CustomItemType.MAGNET);
        setMeta(item, "&5Magnet",
                List.of("&7Pulls dropped items toward its holder.",
                        "&7Range: &f" + config.magnetRange() + " blocks"),
                true);
        return item;
    }

    public ItemStack stormbreaker() {
        ItemStack item = new ItemStack(Material.MACE);
        setIdentity(item, CustomItemType.STORMBREAKER);
        setMeta(item, "&b&lStormbreaker",
                List.of("&7Launches lightning at a distance.",
                        "&8Cooldown: " + config.stormbreakerCooldownSeconds() + " seconds",
                        "&8Crafted at an anvil."),
                true);
        return item;
    }

    public ItemStack almostSniper() {
        ItemStack item = new ItemStack(Material.BOW);
        setIdentity(item, CustomItemType.ALMOST_SNIPER);
        setMeta(item, "&b&lAlmost Sniper",
                List.of("&7Fires an arrow in a straight line.",
                        "&7Damage increases with flight distance.",
                        "&7Ignores armor and never reduces a player below half a heart.",
                        "&8Cooldown: " + config.sniperCooldownSeconds() + " second | Crafted at an anvil."),
                true);
        return item;
    }

    public ItemStack harvestHoe() {
        ItemStack item = new ItemStack(Material.NETHERITE_HOE);
        setIdentity(item, CustomItemType.HARVEST_HOE);
        setMeta(item, "&a&lHarvest Hoe",
                List.of("&7Harvests mature crops and replants them.",
                        "&7Normal harvests consume a matching seed.",
                        "&eSneak + right-click a crop: &farea harvest",
                        "&7Area harvests replant without consuming seeds.",
                        "&8Durable, but not unbreakable.",
                        "&8Crafted at an anvil."),
                false);
        return item;
    }

    public ItemStack amethystWaystone() {
        return amethystWaystone(UUID.randomUUID());
    }

    public ItemStack amethystWaystone(UUID id) {
        ItemStack item = new ItemStack(Material.AMETHYST_SHARD);
        setIdentity(item, CustomItemType.AMETHYST_WAYSTONE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(waystoneIdKey, PersistentDataType.STRING, id.toString());
            item.setItemMeta(meta);
        }
        setMeta(item, "&5&lAmethyst Waystone",
                List.of("&7Right-click a block to bind it.",
                        "&7Right-click again to teleport there.",
                        "&8Cooldown: " + config.waystoneCooldownSeconds() + " seconds | XP cost by distance",
                        "&8ID: " + id),
                true);
        return item;
    }

    public CustomItemType type(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            String value = meta.getPersistentDataContainer().get(typeKey, PersistentDataType.STRING);
            if (value != null) {
                try {
                    return CustomItemType.valueOf(value);
                } catch (IllegalArgumentException ignored) {
                    // Fall through to legacy recognition.
                }
            }
        }
        return legacyType(item);
    }

    public UUID waystoneId(ItemStack item) {
        if (item == null || item.getType() != Material.AMETHYST_SHARD) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            String value = meta.getPersistentDataContainer().get(waystoneIdKey, PersistentDataType.STRING);
            if (value != null) {
                try {
                    return UUID.fromString(value);
                } catch (IllegalArgumentException ignored) {
                    return null;
                }
            }
            if (meta.lore() != null) {
                for (Component line : meta.lore()) {
                    String plain = LEGACY.serialize(line);
                    plain = plain.replace("&8", "").replace("§8", "");
                    int index = plain.indexOf("ID: ");
                    if (index >= 0) {
                        try {
                            return UUID.fromString(plain.substring(index + 4).trim());
                        } catch (IllegalArgumentException ignored) {
                            return null;
                        }
                    }
                }
            }
        }
        return null;
    }

    public boolean ensureWaystoneId(ItemStack item) {
        if (type(item) != CustomItemType.AMETHYST_WAYSTONE || waystoneId(item) != null) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }
        UUID id = UUID.randomUUID();
        meta.getPersistentDataContainer().set(waystoneIdKey, PersistentDataType.STRING, id.toString());
        List<Component> lore = meta.lore();
        List<Component> updated = lore == null ? new ArrayList<>() : new ArrayList<>(lore);
        updated.add(LEGACY.deserialize("&8ID: " + id));
        meta.lore(updated);
        item.setItemMeta(meta);
        return true;
    }

    private void setIdentity(ItemStack item, CustomItemType type) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, type.name());
            item.setItemMeta(meta);
        }
    }

    private void setMeta(ItemStack item, String name, List<String> loreLines) {
        setMeta(item, name, loreLines, false);
    }

    private void setMeta(ItemStack item, String name, List<String> loreLines, boolean glint) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }
        meta.displayName(LEGACY.deserialize(name));
        meta.lore(loreLines.stream().map(LEGACY::deserialize).toList());
        if (glint) {
            meta.setEnchantmentGlintOverride(true);
        }
        item.setItemMeta(meta);
    }

    private CustomItemType legacyType(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return null;
        }
        String name = meta.hasDisplayName() ? LEGACY.serialize(meta.displayName()) : "";
        name = name.toLowerCase(Locale.ROOT);
        if (item.getType() == Material.AMETHYST_SHARD) {
            if (name.contains("magnet part")) {
                return CustomItemType.MAGNET_PART;
            }
            if (name.contains("amethyst waystone")) {
                return CustomItemType.AMETHYST_WAYSTONE;
            }
        }
        if (item.getType() == Material.LODESTONE && name.contains("magnet")) {
            return CustomItemType.MAGNET;
        }
        if (item.getType() == Material.MACE && name.contains("stormbreaker")) {
            return CustomItemType.STORMBREAKER;
        }
        if (item.getType() == Material.BOW && name.contains("almost sniper")) {
            return CustomItemType.ALMOST_SNIPER;
        }
        if (item.getType() == Material.NETHERITE_HOE && name.contains("harvest hoe")) {
            return CustomItemType.HARVEST_HOE;
        }
        return null;
    }
}
