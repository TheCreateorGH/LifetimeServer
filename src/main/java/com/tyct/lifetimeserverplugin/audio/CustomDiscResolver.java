package com.tyct.lifetimeserverplugin.audio;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

final class CustomDiscResolver {
    private CustomDiscResolver() {
    }

    static String referencedFile(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        List<String> candidates = new ArrayList<>();
        for (NamespacedKey key : meta.getPersistentDataContainer().getKeys()) {
            if (!key.getNamespace().equalsIgnoreCase("customdiscs")) {
                continue;
            }
            String value = meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
            if (value != null && !value.isBlank()) {
                candidates.add(value);
            }
        }
        return candidates.stream()
                .filter(value -> {
                    String lower = value.toLowerCase(Locale.ROOT);
                    return lower.endsWith(".wav")
                            || lower.endsWith(".mp3")
                            || lower.endsWith(".flac")
                            || lower.endsWith(".ogg");
                })
                .findFirst()
                .orElse(candidates.isEmpty() ? null : candidates.getFirst());
    }
}
