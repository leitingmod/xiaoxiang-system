package com.leiting.system.points;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** 玩家系统数据：系统点 + 任务进度。随存档保存。 */
public final class SystemPoints {
    public static final Capability<Data> CAP = CapabilityManager.get(new CapabilityToken<>() {});
    private static final ResourceLocation KEY = new ResourceLocation("xiaoxiang_system", "points");

    private SystemPoints() {}

    public static final class Data {
        private long value;

        // 累计计数（只增不减，任务靠差值算进度）
        public long kills;
        public long herbsPicked;
        public long herbsSold;

        // 每日任务
        public long dailyDay = -1;
        public long dailyKillsBase;
        public long dailyHerbsBase;
        public long dailySoldBase;
        public final boolean[] dailyClaimed = new boolean[3];

        // 天道加成的发放标记，防止重复叠加
        public boolean heavenFoundationApplied;
        public boolean heavenGoldenApplied;

        // 刷新任务
        public long refreshCooldownEnd;   // 游戏刻
        public final int[] refreshKind = {-1, -1, -1};
        public final int[] refreshTarget = {0, 0, 0};
        public final long[] refreshBaseKills = new long[3];
        public final long[] refreshBaseHerbs = new long[3];
        public final long[] refreshBaseSold = new long[3];
        public final boolean[] refreshClaimed = new boolean[3];

        public long get() {
            return value;
        }

        public void set(long v) {
            value = Math.max(0L, v);
        }

        public void add(long v) {
            set(value + v);
        }

        public boolean spend(long v) {
            if (v < 0 || value < v) return false;
            value -= v;
            return true;
        }

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putLong("Points", value);
            tag.putLong("Kills", kills);
            tag.putLong("Herbs", herbsPicked);
            tag.putLong("Sold", herbsSold);
            tag.putLong("DailyDay", dailyDay);
            tag.putLong("DailyKillsBase", dailyKillsBase);
            tag.putLong("DailyHerbsBase", dailyHerbsBase);
            tag.putLong("DailySoldBase", dailySoldBase);
            tag.putBoolean("HF", heavenFoundationApplied);
            tag.putBoolean("HG", heavenGoldenApplied);
            tag.putBoolean("D0", dailyClaimed[0]);
            tag.putBoolean("D1", dailyClaimed[1]);
            tag.putBoolean("D2", dailyClaimed[2]);
            tag.putLong("RefreshEnd", refreshCooldownEnd);
            ListTag list = new ListTag();
            for (int i = 0; i < 3; i++) {
                CompoundTag t = new CompoundTag();
                t.putInt("K", refreshKind[i]);
                t.putInt("T", refreshTarget[i]);
                t.putLong("BK", refreshBaseKills[i]);
                t.putLong("BH", refreshBaseHerbs[i]);
                t.putLong("BS", refreshBaseSold[i]);
                t.putBoolean("C", refreshClaimed[i]);
                list.add(t);
            }
            tag.put("Refresh", list);
            return tag;
        }

        public void load(CompoundTag tag) {
            value = Math.max(0L, tag.getLong("Points"));
            kills = tag.getLong("Kills");
            herbsPicked = tag.getLong("Herbs");
            herbsSold = tag.getLong("Sold");
            dailyDay = tag.getLong("DailyDay");
            dailyKillsBase = tag.getLong("DailyKillsBase");
            dailyHerbsBase = tag.getLong("DailyHerbsBase");
            dailySoldBase = tag.getLong("DailySoldBase");
            heavenFoundationApplied = tag.getBoolean("HF");
            heavenGoldenApplied = tag.getBoolean("HG");
            dailyClaimed[0] = tag.getBoolean("D0");
            dailyClaimed[1] = tag.getBoolean("D1");
            dailyClaimed[2] = tag.getBoolean("D2");
            refreshCooldownEnd = tag.getLong("RefreshEnd");
            ListTag list = tag.getList("Refresh", 10);
            for (int i = 0; i < 3 && i < list.size(); i++) {
                CompoundTag t = list.getCompound(i);
                refreshKind[i] = t.getInt("K");
                refreshTarget[i] = t.getInt("T");
                refreshBaseKills[i] = t.getLong("BK");
                refreshBaseHerbs[i] = t.getLong("BH");
                refreshBaseSold[i] = t.getLong("BS");
                refreshClaimed[i] = t.getBoolean("C");
            }
        }
    }

    public static Data data(Player player) {
        return player.getCapability(CAP).orElse(null);
    }

    public static long of(Player player) {
        Data d = data(player);
        return d == null ? 0L : d.get();
    }

    public static boolean spend(Player player, long amount) {
        Data d = data(player);
        return d != null && d.spend(amount);
    }

    public static void add(Player player, long amount) {
        Data d = data(player);
        if (d != null) d.add(amount);
    }

    public static final class Provider implements ICapabilitySerializable<CompoundTag> {
        private final Data back = new Data();
        private final LazyOptional<Data> opt = LazyOptional.of(() -> back);

        @Override
        public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
            return cap == CAP ? opt.cast() : LazyOptional.empty();
        }

        @Override
        public CompoundTag serializeNBT() {
            return back.save();
        }

        @Override
        public void deserializeNBT(CompoundTag nbt) {
            back.load(nbt);
        }
    }

    @Mod.EventBusSubscriber(modid = "xiaoxiang_system", bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void register(RegisterCapabilitiesEvent event) {
            event.register(Data.class);
        }
    }

    @Mod.EventBusSubscriber(modid = "xiaoxiang_system")
    public static final class ForgeBus {
        @SubscribeEvent
        public static void attach(AttachCapabilitiesEvent<Entity> event) {
            if (event.getObject() instanceof Player) {
                event.addCapability(KEY, new Provider());
            }
        }
    }
}
