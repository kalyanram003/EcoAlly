package com.backend.ecoally.service;

import java.util.Map;
import java.util.Optional;

/**
 * Prices live on the server. The client only says which item it wants, so it
 * cannot choose what it pays. Keep in sync with Frontend VirtualStore.tsx.
 */
public final class StoreCatalog {

    private static final Map<String, Integer> PRICES = Map.ofEntries(
            Map.entry("green_frame", 150),
            Map.entry("golden_frame", 500),
            Map.entry("rainbow_frame", 1000),
            Map.entry("fire_streak", 200),
            Map.entry("lightning_streak", 300),
            Map.entry("cosmic_streak", 750),
            Map.entry("forest_wallpaper", 100),
            Map.entry("ocean_wallpaper", 150),
            Map.entry("point_multiplier", 300),
            Map.entry("streak_shield", 250),
            Map.entry("eco_sticker_pack", 80),
            Map.entry("common_chest", 100),
            Map.entry("rare_chest", 300),
            Map.entry("legendary_chest", 750));

    private StoreCatalog() {}

    public static Optional<Integer> priceOf(String itemId) {
        return Optional.ofNullable(PRICES.get(itemId));
    }
}
