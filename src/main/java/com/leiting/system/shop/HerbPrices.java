package com.leiting.system.shop;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.LinkedHashMap;
import java.util.Map;

/** 草药收购价：物品 → 每株多少系统点。改这张表就能调价。 */
public final class HerbPrices {

    private static final Map<ResourceLocation, Integer> PRICES = new LinkedHashMap<>();

    static {
        put("spirit_gathering_flower", 20);   // 聚灵花
        put("clear_heart_orchid", 30);        // 青心兰
        put("flame_pepper", 40);              // 赤炎椒
        put("spring_return_herb", 50);        // 回春草
        put("wind_feather_grass", 60);        // 风羽草
        put("earth_marrow_ginseng", 120);     // 地髓参
        put("blood_ganoderma", 150);          // 血灵芝
        put("golden_chrysanthemum", 200);     // 金蕊菊
        put("youth_bloom", 300);              // 驻颜花
        put("yinyang_flower", 400);           // 阴阳花
        put("snow_soul_lotus", 600);          // 雪魄莲
        put("netherworld_bloom", 800);        // 幽冥花
    }

    private HerbPrices() {}

    private static void put(String path, int price) {
        PRICES.put(new ResourceLocation("xiaoxiang_cultivation", path), price);
    }

    public static int priceOf(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        Item item = stack.getItem();
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
        if (id == null) return 0;
        Integer p = PRICES.get(id);
        return p == null ? 0 : p;
    }

    public static Map<ResourceLocation, Integer> table() {
        return java.util.Collections.unmodifiableMap(PRICES);
    }
}
