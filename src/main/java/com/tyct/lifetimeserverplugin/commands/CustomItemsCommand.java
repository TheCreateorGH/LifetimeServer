package com.tyct.lifetimeserverplugin.commands;

import com.tyct.lifetimeserverplugin.customitems.CustomItemFactory;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class CustomItemsCommand implements CommandExecutor, TabCompleter {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private static final String TITLE = "&8Custom Items";

    private final CustomItemFactory factory;

    public CustomItemsCommand(CustomItemFactory factory) {
        this.factory = factory;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can open the custom item catalog.");
            return true;
        }
        player.openInventory(createCatalog(player));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return List.of();
    }

    public void onInventoryClick(InventoryClickEvent event) {
        if (!TITLE.equals(rawTitle(event.getView().title()))) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            event.setCancelled(true);
            return;
        }
        if (!player.hasPermission("lts.customitems.admin")) {
            event.setCancelled(true);
            player.sendActionBar(LEGACY.deserialize(
                    "&eThis catalog is view-only. &7Only admins can take preview items."));
            return;
        }
        int slot = event.getRawSlot();
        if (slot > 53) {
            event.setCancelled(true);
            return;
        }
        ItemStack item = itemForCatalogSlot(slot);
        if (item != null) {
            event.setCancelled(true);
            Map<Integer, ItemStack> overflow = player.getInventory().addItem(item);
            overflow.values().forEach(leftover ->
                    player.getWorld().dropItemNaturally(player.getLocation(), leftover));
            return;
        }
        event.setCancelled(true);
        if (slot == 16) {
            player.sendMessage(LEGACY.deserialize(
                    "&8[&bItems&8] &7Add future custom items in the marked section of &ecustom-items.sk&7."));
        } else if (slot == 49) {
            player.closeInventory();
        }
    }

    public void onInventoryDrag(InventoryDragEvent event) {
        if (TITLE.equals(rawTitle(event.getView().title()))) {
            event.setCancelled(true);
        }
    }

    private Inventory createCatalog(Player player) {
        Inventory inventory = Bukkit.createInventory(player, 54, LEGACY.deserialize(TITLE));
        inventory.setItem(4, named(Material.NETHER_STAR, "&b&lCustom Items",
                "&7Inspect every custom item and its recipe.", "&7Admins can take preview items."));

        inventory.setItem(10, catalog(factory.magnetPart(),
                "&7A charged piece of a magnet.", "&7Recipe:",
                "&f64 Iron Blocks + 16 Copper Ingots",
                "&7Throw both onto an Enchanting Table.",
                "&8Two parts combine into a Magnet on an Anvil."));
        inventory.setItem(12, catalog(factory.magnet(),
                "&7Pulls dropped items toward its holder.",
                "&7Hold it in your main hand or offhand.",
                "&7Recipe:", "&fThrow 2 Magnet Parts onto an Anvil.",
                "&8The Anvil loses one damage level."));
        inventory.setItem(14, catalog(factory.stormbreaker(),
                "&7Launches lightning at a distance.",
                "&7Cooldown: 8 seconds.", "&7Recipe:",
                "&fThrow 1 Mace, 1 Nether Star, and 4 Lightning Rods onto an Anvil.",
                "&8The Anvil loses one damage level."));
        inventory.setItem(28, catalog(factory.harvestHoe(),
                "&7Harvests mature crops and replants them.",
                "&7Normal harvests consume a matching seed.",
                "&eSneak + right-click: &farea harvest in a 3-block radius.",
                "&7Area harvests replant without consuming seeds.",
                "&7Recipe:",
                "&fThrow 1 Netherite Hoe, 4 Diamonds, and 2 Gold Blocks onto an Anvil.",
                "&8The Anvil loses one damage level."));
        ItemStack waystone = factory.amethystWaystone();
        inventory.setItem(30, catalog(waystone,
                "&7Binds to a budding amethyst, then teleports you back.",
                "&7XP cost scales with distance; cross-dimension travel costs extra.",
                "&7Recipe:",
                "&fThrow 1 Amethyst Shard, 1 Ender Pearl, and 1 Chorus Fruit onto an Enchanting Table.",
                "&8ID: " + factory.waystoneId(waystone)));
        inventory.setItem(32, catalog(factory.almostSniper(),
                "&7Fires an arrow in a straight line.",
                "&7Damage increases with flight distance.",
                "&7Ignores armor and never reduces a player below half a heart.",
                "&7Recipe:",
                "&fDrop 1 Bow, 1 Echo Shard, and 4 Prismarine Shards within 2 blocks of an Anvil.",
                "&8Cooldown: 1 second | The bow loses durability per shot."));

        inventory.setItem(16, named(Material.BOOK, "&eHow this catalog works",
                "&7All players can view recipes here.",
                "&7Only admins can take preview items.",
                "&7No command gives catalog items to regular players.",
                "&8Add future entries in the marked section."));
        inventory.setItem(49, named(Material.BARRIER, "&cClose"));

        ItemStack filler = named(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (inventory.getItem(slot) == null) {
                inventory.setItem(slot, filler);
            }
        }
        return inventory;
    }

    private ItemStack catalog(ItemStack item, String... loreLines) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.lore(java.util.Arrays.stream(loreLines)
                    .map(LEGACY::deserialize)
                    .toList());
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack itemForCatalogSlot(int slot) {
        return switch (slot) {
            case 10 -> factory.magnetPart();
            case 12 -> factory.magnet();
            case 14 -> factory.stormbreaker();
            case 28 -> factory.harvestHoe();
            case 30 -> factory.amethystWaystone();
            case 32 -> factory.almostSniper();
            default -> null;
        };
    }

    private ItemStack named(Material material, String name, String... loreLines) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(LEGACY.deserialize(name));
            if (loreLines.length > 0) {
                meta.lore(java.util.Arrays.stream(loreLines)
                        .map(LEGACY::deserialize)
                        .toList());
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    private String rawTitle(Component title) {
        return LEGACY.serialize(title);
    }
}
