package com.tyct.lifetimeserverplugin.commands;

import com.tyct.lifetimeserverplugin.customitems.CustomItemFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.tyct.lifetimeserverplugin.utils.MessageSender;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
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
    private final MessageSender ms = new MessageSender();

    private final CustomItemFactory factory;



    public CustomItemsCommand(CustomItemFactory factory) {
        this.factory = factory;
    }

    private Component t(String path, String fallback, Player player) {
        Map<String, String> emptyMap = new HashMap<>();
        return ms.translate(path, fallback, emptyMap, player)
                .decoration(TextDecoration.ITALIC, false);
    }

    private String ti(String path, Player player) {
        Map<String, String> emptyMap = new HashMap<>();
        Component translated = ms.translate(path, "&cError in Loading...", emptyMap, player)
                .decoration(TextDecoration.ITALIC, false);
        return LEGACY.serialize(translated);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            ms.send(sender, "customitems.catalog.players-only", "Only players can open the custom item catalog.");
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
            player.sendActionBar(
                    t("customitems.catalog.view-only", "&eThis catalog is view-only. &7Only admins can take preview items.", player));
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
            player.sendMessage(
                    t("customitems.catalog.help", "&8[&bItems&8] &7Add future custom items in the marked section of &ecustom-items.sk&7.", player));
        } else if (slot == 49) {
            player.closeInventory();
        }
    }

    public void onInventoryDrag(InventoryDragEvent event) {
        if (TITLE.equals(rawTitle(event.getView().title()))) {
            event.setCancelled(true);
        }
    }

    private Inventory createCatalog(Player p) {
        Inventory inventory = Bukkit.createInventory(p, 54, LEGACY.deserialize(TITLE));
        inventory.setItem(4, named(Material.NETHER_STAR, ti("customitems.catalog.items.title.line1", p),
                ti("customitems.catalog.items.title.line2", p),
                ti("customitems.catalog.items.title.line3", p)
        ));

        inventory.setItem(10, catalog(factory.magnetPart(),
                ti("customitems.catalog.items.magnetPart.line1", p),
                ti("customitems.catalog.items.magnetPart.line2", p),
                ti("customitems.catalog.items.magnetPart.line3", p),
                ti("customitems.catalog.items.magnetPart.line4", p),
                ti("customitems.catalog.items.magnetPart.line5", p)

        ));
        inventory.setItem(12, catalog(factory.magnet(),
                ti("customitems.catalog.items.magnet.line1", p),
                ti("customitems.catalog.items.magnet.line2", p),
                ti("customitems.catalog.items.magnet.line3", p),
                ti("customitems.catalog.items.magnet.line4", p),
                ti("customitems.catalog.items.magnet.line5", p)
        ));
        inventory.setItem(14, catalog(factory.stormbreaker(),
                ti("customitems.catalog.items.stormbreaker.line1", p),
                ti("customitems.catalog.items.strombreaker.line2", p),
                ti("customitems.catalog.items.strombreaker.line3", p),
                ti("customitems.catalog.items.strombreaker.line4", p),
                ti("customitems.catalog.items.strombreaker.line5", p)
        ));
        inventory.setItem(28, catalog(factory.harvestHoe(),
                ti("customitems.catalog.items.harvestHoe.line1", p),
                ti("customitems.catalog.items.harvestHoe.line2", p),
                ti("customitems.catalog.items.harvestHoe.line3", p),
                ti("customitems.catalog.items.harvestHoe.line4", p),
                ti("customitems.catalog.items.harvestHoe.line5", p),
                ti("customitems.catalog.items.harvestHoe.line6", p),
                ti("customitems.catalog.items.harvestHoe.line7", p)
        ));
        ItemStack waystone = factory.amethystWaystone();
        Map<String, String> waystonePlaceholderMap = Map.of("waystoneId", factory.waystoneId(waystone).toString());
        inventory.setItem(30, catalog(waystone,
                ti("customitems.catalog.items.waystone.line1", p),
                ti("customitems.catalog.items.waystone.line2", p),
                ti("customitems.catalog.items.waystone.line3", p),
                ti("customitems.catalog.items.waystone.line4", p),
                LEGACY.serialize(ms.translate("customitems.catalog.items.waystone.line5", "&cError at Loading...", waystonePlaceholderMap, p))
        ));
        inventory.setItem(32, catalog(factory.almostSniper(),
                ti("customitems.catalog.items.almostSniper.line1", p),
                ti("customitems.catalog.items.almostSniper.line2", p),
                ti("customitems.catalog.items.almostSniper.line3", p),
                ti("customitems.catalog.items.almostSniper.line4", p),
                ti("customitems.catalog.items.almostSniper.line5", p),
                ti("customitems.catalog.items.almostSniper.line6", p)
        ));
        inventory.setItem(16, named(Material.BOOK, ti("customitems.catalog.items.how-it-works.name", p),
                ti("customitems.catalog.items.how-it-works.line1", p),
                ti("customitems.catalog.items.how-it-works.line2", p),
                ti("customitems.catalog.items.how-it-works.line3", p),
                ti("customitems.catalog.items.how-it-works.line4", p)
        ));
        inventory.setItem(49, named(Material.BARRIER, ti("customitems.catalog.close", p)));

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
