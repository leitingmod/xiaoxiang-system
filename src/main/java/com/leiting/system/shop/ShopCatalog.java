package com.leiting.system.shop;

import java.util.ArrayList;
import java.util.List;

/** 商城货架：左侧是卖价（草药），这里是买价。改这张表就能改商品和价格。 */
public final class ShopCatalog {

    public record Good(String itemId, int price, String label) {}

    private static final List<Good> GOODS = new ArrayList<>();

    static {
        // 丹药：价格按品阶往上翻
        add("pill_qi_recovery_low", 200, "下品回灵丹");
        add("pill_qi_recovery_mid", 600, "中品回灵丹");
        add("pill_qi_recovery_high", 1800, "上品回灵丹");
        add("pill_cultivation_low", 400, "下品修为丹");
        add("pill_cultivation_mid", 1200, "中品修为丹");
        add("pill_cultivation_high", 3600, "上品修为丹");
        add("pill_clear_mind_low", 300, "下品清心丹");
        add("pill_clear_mind_mid", 900, "中品清心丹");
        add("pill_rejuvenation_low", 300, "下品回春丹");
        add("pill_rejuvenation_mid", 900, "中品回春丹");
        // 草药：买回来比卖出去贵，避免刷差价
        add("spirit_gathering_flower", 60, "聚灵花");
        add("clear_heart_orchid", 90, "青心兰");
        add("spring_return_herb", 150, "回春草");
        add("blood_ganoderma", 450, "血灵芝");
        add("snow_soul_lotus", 1800, "雪魄莲");
    }

    private ShopCatalog() {}

    private static void add(String id, int price, String label) {
        GOODS.add(new Good(id, price, label));
    }

    public static List<Good> goods() {
        return GOODS;
    }
}
