package com.leiting.system.task;

import com.leiting.system.points.SystemPoints;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Random;

/** 每日任务 + 可刷新的悬赏任务。计数全靠事件累加，这里只算进度和结算。 */
public final class Tasks {

    public static final int KIND_KILL = 0;
    public static final int KIND_HERB = 1;
    public static final int KIND_SELL = 2;

    public static final long REFRESH_COOLDOWN_TICKS = 30L * 20L;

    public record Def(int kind, int target, long reward) {}

    private static final Def[] DAILY = {
            new Def(KIND_KILL, 20, 15000),
            new Def(KIND_HERB, 10, 12000),
            new Def(KIND_SELL, 20, 10000),
    };

    private static final Def[] POOL = {
            new Def(KIND_KILL, 8, 4000),
            new Def(KIND_KILL, 15, 7000),
            new Def(KIND_HERB, 5, 3500),
            new Def(KIND_HERB, 12, 6500),
            new Def(KIND_SELL, 10, 3000),
            new Def(KIND_SELL, 25, 6500),
    };

    private Tasks() {}

    public static Def daily(int i) {
        return DAILY[i];
    }

    public static String dailyLabel(int i) {
        return switch (DAILY[i].kind()) {
            case KIND_KILL -> "击杀 " + DAILY[i].target() + " 只妖兽";
            case KIND_HERB -> "采集 " + DAILY[i].target() + " 株灵植";
            default -> "卖给系统 " + DAILY[i].target() + " 份草药";
        };
    }

    public static String refreshLabel(int i, SystemPoints.Data d) {
        int kind = d.refreshKind[i];
        if (kind < 0) return "点下面的按钮刷新悬赏";
        return switch (kind) {
            case KIND_KILL -> "击杀 " + d.refreshTarget[i] + " 只妖兽";
            case KIND_HERB -> "采集 " + d.refreshTarget[i] + " 株灵植";
            default -> "卖给系统 " + d.refreshTarget[i] + " 份草药";
        };
    }

    private static long counter(SystemPoints.Data d, int kind) {
        return switch (kind) {
            case KIND_KILL -> d.kills;
            case KIND_HERB -> d.herbsPicked;
            default -> d.herbsSold;
        };
    }

    public static long dailyProgress(SystemPoints.Data d, int i) {
        Def def = DAILY[i];
        long base = switch (def.kind()) {
            case KIND_KILL -> d.dailyKillsBase;
            case KIND_HERB -> d.dailyHerbsBase;
            default -> d.dailySoldBase;
        };
        return Math.max(0, Math.min(def.target(), counter(d, def.kind()) - base));
    }

    public static long refreshProgress(SystemPoints.Data d, int i) {
        if (d.refreshKind[i] < 0) return 0;
        long base = switch (d.refreshKind[i]) {
            case KIND_KILL -> d.refreshBaseKills[i];
            case KIND_HERB -> d.refreshBaseHerbs[i];
            default -> d.refreshBaseSold[i];
        };
        return Math.max(0, Math.min(d.refreshTarget[i], counter(d, d.refreshKind[i]) - base));
    }

    /** 跨天了就把每日任务重置。 */
    public static void ensureDaily(SystemPoints.Data d, long day) {
        if (d.dailyDay == day) return;
        d.dailyDay = day;
        d.dailyKillsBase = d.kills;
        d.dailyHerbsBase = d.herbsPicked;
        d.dailySoldBase = d.herbsSold;
        for (int i = 0; i < 3; i++) d.dailyClaimed[i] = false;
    }

    public static boolean claimDaily(ServerPlayer player, int i) {
        SystemPoints.Data d = SystemPoints.data(player);
        if (d == null || i < 0 || i > 2) return false;
        ensureDaily(d, player.level().getGameTime() / 24000L);
        if (d.dailyClaimed[i]) {
            player.displayClientMessage(Component.literal("这个今天领过了"), false);
            return false;
        }
        if (dailyProgress(d, i) < DAILY[i].target()) {
            player.displayClientMessage(Component.literal("还没完成"), false);
            return false;
        }
        d.dailyClaimed[i] = true;
        d.add(DAILY[i].reward());
        player.displayClientMessage(Component.literal("每日任务完成，获得 " + DAILY[i].reward() + " 系统点"), false);
        return true;
    }

    public static boolean claimRefresh(ServerPlayer player, int i) {
        SystemPoints.Data d = SystemPoints.data(player);
        if (d == null || i < 0 || i > 2 || d.refreshKind[i] < 0 || d.refreshClaimed[i]) return false;
        if (refreshProgress(d, i) < d.refreshTarget[i]) {
            player.displayClientMessage(Component.literal("还没完成"), false);
            return false;
        }
        d.refreshClaimed[i] = true;
        long reward = switch (d.refreshKind[i]) {
            case KIND_KILL -> d.refreshTarget[i] * 450L;
            case KIND_HERB -> d.refreshTarget[i] * 320L;
            default -> d.refreshTarget[i] * 260L;
        };
        d.add(reward);
        player.displayClientMessage(Component.literal("悬赏完成，获得 " + reward + " 系统点"), false);
        return true;
    }

    /** 主动刷新，30 秒冷却。 */
    public static void rollRefresh(ServerPlayer player) {
        SystemPoints.Data d = SystemPoints.data(player);
        if (d == null) return;
        long now = player.level().getGameTime();
        if (now < d.refreshCooldownEnd) {
            long left = (d.refreshCooldownEnd - now) / 20L;
            player.displayClientMessage(Component.literal("刷新冷却中，还要 " + Math.max(1, left) + " 秒"), false);
            return;
        }
        Random rnd = new Random(player.getRandom().nextLong() ^ now);
        for (int i = 0; i < 3; i++) {
            Def def = POOL[rnd.nextInt(POOL.length)];
            d.refreshKind[i] = def.kind();
            d.refreshTarget[i] = def.target();
            d.refreshBaseKills[i] = d.kills;
            d.refreshBaseHerbs[i] = d.herbsPicked;
            d.refreshBaseSold[i] = d.herbsSold;
            d.refreshClaimed[i] = false;
        }
        d.refreshCooldownEnd = now + REFRESH_COOLDOWN_TICKS;
        player.displayClientMessage(Component.literal("悬赏已刷新，30 秒后可再刷"), false);
    }

    public static long refreshCooldownLeft(SystemPoints.Data d, long gameTime) {
        return Math.max(0, d.refreshCooldownEnd - gameTime);
    }
}
