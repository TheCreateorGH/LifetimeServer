package com.tyct.lifetimeserverplugin.audio;

import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;

public final class AudioSystemListener {
    private final AudioSystemModule module;

    public AudioSystemListener(AudioSystemModule module) {
        this.module = module;
    }

    public void onInteract(PlayerInteractEvent event) {
        if (!module.isEnabled() || event.getClickedBlock() == null
                || event.getClickedBlock().getType() != org.bukkit.Material.JUKEBOX
                || event.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (event.getItem() != null
                && (CustomDiscResolver.referencedFile(event.getItem()) != null
                || event.getItem().getType().name().startsWith("MUSIC_DISC_"))) {
            module.handleDiscInserted(event.getClickedBlock().getLocation(), event.getItem());
        } else if (event.getItem() == null || event.getItem().getType().isAir()) {
            module.stopAt(event.getClickedBlock().getLocation());
        }
    }

    public void onBreak(BlockBreakEvent event) {
        module.handleBlockBreak(event.getBlock());
    }

    public void onEntityExplode(EntityExplodeEvent event) {
        module.handleExplosion(event.blockList());
    }

    public void onBlockExplode(BlockExplodeEvent event) {
        module.handleExplosion(event.blockList());
    }
}
