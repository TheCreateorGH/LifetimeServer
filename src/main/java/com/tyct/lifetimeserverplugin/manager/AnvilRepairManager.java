package com.tyct.lifetimeserverplugin.manager;

import com.tyct.lifetimeserverplugin.LifetimeServer;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public final class AnvilRepairManager {
    private static final LegacyComponentSerializer LEGACY_SERIALIZER =
            LegacyComponentSerializer.legacyAmpersand();

    private final JavaPlugin plugin;
    public AnvilRepairManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) {
            return;
        }

        Block block = event.getClickedBlock();
        if (!isAnvil(block.getType())) {
            return;
        }

        EquipmentSlot hand = findIronHand(event.getPlayer(), event.getHand());
        if (hand == null) {
            return;
        }

        event.setCancelled(true);
        if (block.getType() == Material.DAMAGED_ANVIL) {
            setAnvilTypePreservingFacing(block, Material.CHIPPED_ANVIL);
        } else if (block.getType() == Material.CHIPPED_ANVIL) {
            setAnvilTypePreservingFacing(block, Material.ANVIL);
        } else {
            sendActionBar(event.getPlayer(), "anvil-repair.already-undamaged",
                    "&8[&6Anvil Repair&8] &7This anvil is already undamaged.");
            return;
        }

        ItemStack held = event.getPlayer().getInventory().getItem(hand);
        held.setAmount(held.getAmount() - 1);
        event.getPlayer().getInventory().setItem(hand, held);

        block.getWorld().playSound(block.getLocation(), Sound.BLOCK_ANVIL_USE, 0.8f, 1.3f);
        block.getWorld().spawnParticle(Particle.ENCHANTED_HIT, block.getLocation().add(0.5, 0.5, 0.5), 1);
        sendActionBar(event.getPlayer(), "anvil-repair.success",
                "&8[&6Anvil Repair&8] &aAnvil repaired by one level.");
    }

    private EquipmentSlot findIronHand(Player player, EquipmentSlot eventHand) {
        if (eventHand == EquipmentSlot.HAND
                && player.getInventory().getItemInMainHand().getType() == Material.IRON_INGOT) {
            return EquipmentSlot.HAND;
        }
        if (eventHand == EquipmentSlot.OFF_HAND
                && player.getInventory().getItemInOffHand().getType() == Material.IRON_INGOT) {
            return EquipmentSlot.OFF_HAND;
        }
        if (player.getInventory().getItemInMainHand().getType() == Material.IRON_INGOT) {
            return EquipmentSlot.HAND;
        }
        if (player.getInventory().getItemInOffHand().getType() == Material.IRON_INGOT) {
            return EquipmentSlot.OFF_HAND;
        }
        return null;
    }

    private boolean isAnvil(Material material) {
        return material == Material.ANVIL
                || material == Material.CHIPPED_ANVIL
                || material == Material.DAMAGED_ANVIL;
    }

    private void setAnvilTypePreservingFacing(Block block, Material material) {
        BlockData oldData = block.getBlockData();
        BlockData newData = plugin.getServer().createBlockData(material);
        if (oldData instanceof Directional oldDirectional
                && newData instanceof Directional newDirectional) {
            newDirectional.setFacing(oldDirectional.getFacing());
        }
        block.setBlockData(newData, false);
    }

    private void sendActionBar(Player player, String path, String fallback) {
        String message = ((LifetimeServer) plugin).getLanguage().getString("messages." + path, fallback);
        player.sendActionBar(LEGACY_SERIALIZER.deserialize(message));
    }
}
