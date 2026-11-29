package com.leiting.system.shop;

import com.leiting.system.points.SystemPoints;
import com.xiaoxiang.cultivation.cultivation.CultivationCapability;
import com.xiaoxiang.cultivation.cultivation.CultivationBonusCategory;
import com.xiaoxiang.cultivation.cultivation.CultivationData;
import com.xiaoxiang.cultivation.cultivation.FoundationDao;
import com.xiaoxiang.cultivation.cultivation.GoldenCoreDao;
import com.xiaoxiang.cultivation.cultivation.realm.Realm;
import com.xiaoxiang.cultivation.cultivation.realm.SubStage;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Optional;

/** 服务端逻辑：买、升小境界、天道突破。全部走核心模组自己的接口。 */
public final class SystemService {

    public static final long SUB_STAGE_COST = 100_000L;
    public static final long HEAVEN_COST = 500_000L;

    /** 天道额外给的东西：灵力上限、修炼效率、回灵。单位是百分比。 */
    public static final int HEAVEN_MAX_QI = 20;
    public static final int HEAVEN_CULTIVATION = 20;
    public static final int HEAVEN_QI_RECOVERY = 10;

    /** 天道加成只发一次，靠玩家数据里的标记挡住重复发放。 */
    public static void applyHeavenBonuses(Player player, CultivationData cd, SystemPoints.Data sd) {
        if (sd == null) return;
        if (cd.getFoundationDao() == FoundationDao.HEAVEN && !sd.heavenFoundationApplied) {
            giveBonus(cd, CultivationBonusCategory.MAX_QI, HEAVEN_MAX_QI);
            giveBonus(cd, CultivationBonusCategory.CULTIVATION_EFFICIENCY, HEAVEN_CULTIVATION);
            giveBonus(cd, CultivationBonusCategory.QI_RECOVERY, HEAVEN_QI_RECOVERY);
            sd.heavenFoundationApplied = true;
        }
        if (cd.getGoldenCoreDao() == GoldenCoreDao.HEAVEN && !sd.heavenGoldenApplied) {
            giveBonus(cd, CultivationBonusCategory.MAX_QI, HEAVEN_MAX_QI);
            giveBonus(cd, CultivationBonusCategory.CULTIVATION_EFFICIENCY, HEAVEN_CULTIVATION);
            giveBonus(cd, CultivationBonusCategory.QI_RECOVERY, HEAVEN_QI_RECOVERY);
            sd.heavenGoldenApplied = true;
        }
    }

    private static void giveBonus(CultivationData cd, CultivationBonusCategory cat, int addPercent) {
        int now = cd.getBonusCategoryIntensity(cat);
        cd.setBonusCategoryIntensity(cat, now + addPercent);
    }

    private SystemService() {}

    private static void tell(Player p, String msg) {
        p.displayClientMessage(Component.literal(msg), false);
    }

    /** 买东西。 */
    public static void buy(Player player, String itemId, int count) {
        if (count <= 0 || count > 4096) return;
        for (ShopCatalog.Good g : ShopCatalog.goods()) {
            if (!g.itemId().equals(itemId)) continue;
            long cost = (long) g.price() * count;
            if (SystemPoints.of(player) < cost) {
                tell(player, "系统点不够，需要 " + cost);
                return;
            }
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("xiaoxiang_cultivation", itemId));
            if (item == null) {
                tell(player, "这个商品不存在");
                return;
            }
            if (!SystemPoints.spend(player, cost)) {
                tell(player, "扣点失败");
                return;
            }
            ItemStack stack = new ItemStack(item, Math.min(count, item.getMaxStackSize()));
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
            player.getInventory().setChanged();
            tell(player, "买到 " + g.label() + " x" + count + "，花费 " + cost + " 系统点");
            return;
        }
    }

    /** 花 10 万升一步。走核心模组自己的 advanceOnSuccess，奖励一个不少。 */
    public static void upgradeSubStage(Player player) {
        Optional<CultivationData> opt = CultivationCapability.get(player);
        if (opt.isEmpty()) {
            tell(player, "读取境界失败");
            return;
        }
        CultivationData cd = opt.get();
        Realm realm = cd.getRealm();
        SubStage sub = cd.getSubStage() == null ? SubStage.EARLY : cd.getSubStage();

        if (realm.hasSubStages() && sub == SubStage.PEAK) {
            tell(player, "已经圆满，再往上是【" + safeName(realm.next()) + "】大突破，请用天道突破");
            return;
        }
        if (!SystemPoints.spend(player, SUB_STAGE_COST)) {
            tell(player, "系统点不够，升一步需要 " + SUB_STAGE_COST);
            return;
        }
        Realm beforeRealm = cd.getRealm();
        SubStage beforeSub = cd.getSubStage();
        long beforeLayer = cd.getQiLayer();

        cd.setCultivationProgress(cd.getMaxCultivation());
        cd.advanceOnSuccess();

        Realm afterRealm = cd.getRealm();
        SubStage afterSub = cd.getSubStage();
        if (beforeRealm == afterRealm && beforeSub == afterSub && beforeLayer == cd.getQiLayer()) {
            SystemPoints.add(player, SUB_STAGE_COST);
            tell(player, "这一步推不动，先把修为练满或者看看境界限制");
            return;
        }
        tell(player, "境界提升：" + safeName(afterRealm) + " · " + subName(afterSub)
                + (beforeLayer != cd.getQiLayer() ? "（层数 " + cd.getQiLayer() + "）" : ""));
    }

    /**
     * 五十万走天道。内部走核心模组真正的突破流程，
     * 路线、真元、属性、法术解锁全都按天道那份给，不只是改个名字。
     */
    public static void heavenBreakthrough(Player player) {
        Optional<CultivationData> opt = CultivationCapability.get(player);
        if (opt.isEmpty()) {
            tell(player, "读取境界失败");
            return;
        }
        CultivationData cd = opt.get();
        Realm realm = cd.getRealm();
        SubStage sub = cd.getSubStage() == null ? SubStage.EARLY : cd.getSubStage();

        // 一、炼气圆满（13 层）→ 天道筑基
        if (realm == Realm.QI_REFINING) {
            if (cd.getQiLayer() < 13L || sub != SubStage.PEAK) {
                tell(player, "炼气要 13 层且大圆满才能天道筑基（现在是 " + cd.getQiLayer() + " 层·" + subName(sub) + "）");
                return;
            }
            if (!SystemPoints.spend(player, HEAVEN_COST)) {
                tell(player, "系统点不够，天道筑基需要 " + HEAVEN_COST);
                return;
            }
            cd.setPendingFoundationDao(FoundationDao.HEAVEN);
            cd.setCultivationProgress(cd.getMaxCultivation());
            cd.advanceOnSuccess();
            if (cd.getRealm() == Realm.QI_REFINING) {
                SystemPoints.add(player, HEAVEN_COST);
                tell(player, "突破没生效，核心模组拦下了这一步");
                return;
            }
            applyHeavenBonuses(player, cd, SystemPoints.data(player));
            tell(player, "天道垂青，踏入【" + safeName(cd.getRealm()) + " · " + subName(cd.getSubStage())
                    + "】，路线：天道，灵力上限+" + HEAVEN_MAX_QI + "%、修炼效率+" + HEAVEN_CULTIVATION + "%");
            return;
        }

        // 二、筑基圆满 → 天道金丹
        if (realm == Realm.FOUNDATION_BUILDING) {
            if (sub != SubStage.PEAK) {
                tell(player, "筑基要大圆满才能结天道丹（现在是" + subName(sub) + "）");
                return;
            }
            if (!SystemPoints.spend(player, HEAVEN_COST)) {
                tell(player, "系统点不够，天道金丹需要 " + HEAVEN_COST);
                return;
            }
            cd.setPendingGoldenCoreDao(GoldenCoreDao.HEAVEN);
            cd.setCultivationProgress(cd.getMaxCultivation());
            cd.advanceOnSuccess();
            if (cd.getRealm() == Realm.FOUNDATION_BUILDING) {
                SystemPoints.add(player, HEAVEN_COST);
                tell(player, "突破没生效，核心模组拦下了这一步");
                return;
            }
            applyHeavenBonuses(player, cd, SystemPoints.data(player));
            tell(player, "天道垂青，踏入【" + safeName(cd.getRealm()) + " · " + subName(cd.getSubStage())
                    + "】，路线：天道，灵力上限+" + HEAVEN_MAX_QI + "%、修炼效率+" + HEAVEN_CULTIVATION + "%");
            return;
        }

        // 三、老存档补救：境界到了但路线空白
        if (realm == Realm.FOUNDATION_BUILDING && cd.getFoundationDao() == FoundationDao.NONE) {
            if (!SystemPoints.spend(player, HEAVEN_COST)) {
                tell(player, "系统点不够，补天道筑基需要 " + HEAVEN_COST);
                return;
            }
            cd.setFoundationDao(FoundationDao.HEAVEN);
            tell(player, "天道以力补之：筑基路线已改为天道");
            return;
        }
        if (realm == Realm.GOLDEN_CORE && cd.getGoldenCoreDao() == GoldenCoreDao.NONE) {
            if (!SystemPoints.spend(player, HEAVEN_COST)) {
                tell(player, "系统点不够，补天道金丹需要 " + HEAVEN_COST);
                return;
            }
            cd.setGoldenCoreDao(GoldenCoreDao.HEAVEN);
            tell(player, "天道以力补之：金丹路线已改为天道");
            return;
        }

        tell(player, "天道突破只对炼气圆满、筑基圆满这关生效，以及修补空白路线");
    }

    private static String safeName(Realm r) {
        try {
            return r.displayName().getString();
        } catch (Throwable t) {
            return r.id();
        }
    }

    public static String subName(SubStage s) {
        return switch (s) {
            case EARLY -> "初期";
            case MIDDLE -> "中期";
            case LATE -> "后期";
            case PEAK -> "圆满";
        };
    }
}
