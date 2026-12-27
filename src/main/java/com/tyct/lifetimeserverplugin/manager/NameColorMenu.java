package com.tyct.lifetimeserverplugin.manager;

import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Map;

public final class NameColorMenu {
    private static final String TITLE = "&8Name Colors";
    private static final Map<Integer, String> COLOR_SLOTS = Map.ofEntries(
            Map.entry(10, "black"),
            Map.entry(11, "dark_blue"),
            Map.entry(12, "dark_green"),
            Map.entry(13, "dark_aqua"),
            Map.entry(14, "dark_red"),
            Map.entry(15, "dark_purple"),
            Map.entry(16, "gold"),
            Map.entry(19, "gray"),
            Map.entry(20, "dark_gray"),
            Map.entry(21, "blue"),
            Map.entry(22, "green"),
            Map.entry(23, "aqua"),
            Map.entry(24, "red"),
            Map.entry(25, "light_purple"),
            Map.entry(28, "yellow"),
            Map.entry(29, "white"));

    private final NameColorManager colors;

    public NameColorMenu(NameColorManager colors) {
        this.colors = colors;
    }

    public void open(Player player) {
        Inventory inventory = Bukkit.createInventory(new Holder(), 54, TITLE);
        ItemStack filler = named(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int slot = 0; slot < 54; slot++) {
            inventory.setItem(slot, filler);
        }
        inventory.setItem(4, named(Material.NAME_TAG, "&d&lYour Name Color"));
        inventory.setItem(10, named(Material.BLACK_WOOL, "&0Black"));
        inventory.setItem(11, named(Material.BLUE_WOOL, "&1Dark Blue"));
        inventory.setItem(12, named(Material.GREEN_WOOL, "&2Dark Green"));
        inventory.setItem(13, named(Material.CYAN_WOOL, "&3Dark Aqua"));
        inventory.setItem(14, named(Material.RED_WOOL, "&4Dark Red"));
        inventory.setItem(15, named(Material.PURPLE_WOOL, "&5Dark Purple"));
        inventory.setItem(16, named(Material.ORANGE_WOOL, "&6Gold"));
        inventory.setItem(19, named(Material.GRAY_WOOL, "&7Gray"));
        inventory.setItem(20, named(Material.LIGHT_GRAY_WOOL, "&8Dark Gray"));
        inventory.setItem(21, named(Material.BLUE_WOOL, "&9Blue"));
        inventory.setItem(22, named(Material.GREEN_WOOL, "&aGreen"));
        inventory.setItem(23, named(Material.CYAN_WOOL, "&bAqua"));
        inventory.setItem(24, named(Material.RED_WOOL, "&cRed"));
        inventory.setItem(25, named(Material.PURPLE_WOOL, "&dLight Purple"));
        inventory.setItem(28, named(Material.YELLOW_WOOL, "&eYellow"));
        inventory.setItem(29, named(Material.WHITE_WOOL, "&fWhite"));
        inventory.setItem(49, named(Material.ARROW, "&eBack"));
        inventory.setItem(53, named(Material.BARRIER, "&cClose"));
        player.openInventory(inventory);
    }

    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof Holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() != top) {
            return;
        }
        Integer slot = event.getSlot();
        String color = slot == null ? null : COLOR_SLOTS.get(slot);
        if (color != null) {
            if (colors.setColor(player, color)) {
                open(player);
            }
            return;
        }
        if (slot == 49 || slot == 53) {
            player.closeInventory();
        }
    }

    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof Holder) {
            event.setCancelled(true);
        }
    }

    private static ItemStack named(Material material, String legacyName) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(LegacyComponentSerializer.legacyAmpersand().deserialize(legacyName)
                    .decoration(TextDecoration.ITALIC, false));
            item.setItemMeta(meta);
        }
        return item;
    }

    private static final class Holder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}