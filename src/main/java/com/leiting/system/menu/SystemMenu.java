package com.leiting.system.menu;

import com.leiting.system.points.SystemPoints;
import com.leiting.system.shop.HerbPrices;
import com.xiaoxiang.cultivation.cultivation.CultivationCapability;
import com.xiaoxiang.cultivation.cultivation.realm.Realm;
import com.xiaoxiang.cultivation.cultivation.realm.SubStage;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/**
 * 系统界面。数据全部走 ContainerData（只装 int），
 * 所以 long 值拆成高低两段传，堆叠上限调到几亿也不怕溢出。
 */
public class SystemMenu extends AbstractContainerMenu {

    public static final int PTS_LO = 0, PTS_HI = 1;
    public static final int REALM = 2, SUB = 3;
    public static final int QI_LO = 4, QI_HI = 5;
    public static final int MAX_QI_LO = 6, MAX_QI_HI = 7;
    public static final int LAYER_LO = 8, LAYER_HI = 9;
    public static final int GAIN_LO = 10, GAIN_HI = 11;
    // 任务数据：每日 3 条 + 悬赏 3 条
    public static final int DAY_PROG = 12, DAY_TARGET = 15, DAY_CLAIMED = 18;
    public static final int REF_PROG = 21, REF_TARGET = 24, REF_KIND = 27, REF_CLAIMED = 30;
    public static final int REF_COOLDOWN = 33;
    public static final int DATA_COUNT = 34;

    public static final int BUTTON_SELL_ALL = 0;

    private final ContainerData data;
    private final Player owner;

    public SystemMenu(int id, Inventory inv) {
        this(id, inv, inv.player);
    }

    public SystemMenu(int id, Inventory inv, Player player) {
        super(com.leiting.system.registry.ModMenus.SYSTEM.get(), id);
        this.owner = player;
        this.data = new SimpleContainerData(DATA_COUNT);
        this.addDataSlots(this.data);
        refresh();
    }

    public static long join(int lo, int hi) {
        return ((long) hi << 32) | (lo & 0xFFFFFFFFL);
    }

    private static void split(ContainerData d, int loIdx, int hiIdx, long value) {
        d.set(loIdx, (int) (value & 0xFFFFFFFFL));
        d.set(hiIdx, (int) (value >>> 32));
    }

    public void refresh() {
        split(data, PTS_LO, PTS_HI, SystemPoints.of(owner));
        var sd = SystemPoints.data(owner);
        if (sd != null) {
            long day = owner.level().getGameTime() / 24000L;
            com.leiting.system.task.Tasks.ensureDaily(sd, day);
            for (int i = 0; i < 3; i++) {
                data.set(DAY_PROG + i, (int) com.leiting.system.task.Tasks.dailyProgress(sd, i));
                data.set(DAY_TARGET + i, com.leiting.system.task.Tasks.daily(i).target());
                data.set(DAY_CLAIMED + i, sd.dailyClaimed[i] ? 1 : 0);
                data.set(REF_PROG + i, (int) com.leiting.system.task.Tasks.refreshProgress(sd, i));
                data.set(REF_TARGET + i, sd.refreshKind[i] < 0 ? 0 : sd.refreshTarget[i]);
                data.set(REF_KIND + i, sd.refreshKind[i]);
                data.set(REF_CLAIMED + i, sd.refreshClaimed[i] ? 1 : 0);
            }
            data.set(REF_COOLDOWN, (int) (com.leiting.system.task.Tasks.refreshCooldownLeft(sd, owner.level().getGameTime()) / 20L));
        }
        CultivationCapability.get(owner).ifPresentOrElse(cd -> {
            com.leiting.system.shop.SystemService.applyHeavenBonuses(owner, cd, sd);
            Realm realm = cd.getRealm();
            SubStage sub = cd.getSubStage() == null ? SubStage.EARLY : cd.getSubStage();
            data.set(REALM, realm.ordinal());
            data.set(SUB, sub.ordinal());
            split(data, QI_LO, QI_HI, cd.getCurrentQi());
            split(data, MAX_QI_LO, MAX_QI_HI, Math.max(0, realm.maxQi(sub)));
            split(data, LAYER_LO, LAYER_HI, cd.getQiLayer());
        }, () -> {
            data.set(REALM, 0);
            data.set(SUB, 0);
            split(data, QI_LO, QI_HI, 0);
            split(data, MAX_QI_LO, MAX_QI_HI, 0);
            split(data, LAYER_LO, LAYER_HI, 0);
        });
    }

    public ContainerData data() {
        return data;
    }

    public int get(int index) {
        return data.get(index);
    }

    public long getLong(int loIdx, int hiIdx) {
        return join(data.get(loIdx), data.get(hiIdx));
    }

    @Override
    public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_SELL_ALL) {
            long gain = sellAllHerbs(player);
            split(data, GAIN_LO, GAIN_HI, gain);
            refresh();
            return true;
        }
        return false;
    }

    /** 从指定背包槽位卖掉 count 个。返回实际得到的系统点。 */
    public static long sellFromSlot(Player player, int slot, int count) {
        Inventory inv = player.getInventory();
        if (slot < 0 || slot >= inv.getContainerSize()) return 0;
        if (count <= 0) return 0;
        ItemStack stack = inv.getItem(slot);
        if (stack.isEmpty()) return 0;
        int unit = HerbPrices.priceOf(stack);
        if (unit <= 0) return 0;
        int take = Math.min(count, stack.getCount());
        long gain = (long) unit * take;
        stack.shrink(take);
        if (stack.isEmpty()) inv.setItem(slot, ItemStack.EMPTY);
        inv.setChanged();
        player.getInventory().setChanged();
        SystemPoints.add(player, gain);
        var sd = SystemPoints.data(player);
        if (sd != null) sd.herbsSold += take;
        return gain;
    }

    /** 一键把背包里所有能卖的草药都卖掉。 */
    public static long sellAllHerbs(Player player) {
        long total = 0;
        int soldCount = 0;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) continue;
            int unit = HerbPrices.priceOf(stack);
            if (unit <= 0) continue;
            total += (long) unit * stack.getCount();
            soldCount += stack.getCount();
            inv.setItem(i, ItemStack.EMPTY);
        }
        if (total > 0) {
            SystemPoints.add(player, total);
            var sd0 = SystemPoints.data(player);
            if (sd0 != null) sd0.herbsSold += soldCount;
            inv.setChanged();
            player.getInventory().setChanged();
        }
        return total;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
