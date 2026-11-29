package com.leiting.system.client;

import com.leiting.system.menu.SystemMenu;
import com.leiting.system.network.SystemNetwork;
import com.leiting.system.shop.HerbPrices;
import com.leiting.system.shop.ShopCatalog;
import com.leiting.system.shop.SystemService;
import com.xiaoxiang.cultivation.cultivation.realm.Realm;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 系统界面：状态 / 出售 / 购买 / 境界 四个页签。 */
public class SystemScreen extends AbstractContainerScreen<SystemMenu> {

    private static final int ROW_H = 19;
    private static final int MAX_ROWS = 7;

    private int page = 0;
    private int selected = -1;
    private int scroll = 0;
    private double sliderValue = 0.0;
    private int sliderMax = 1;

    public SystemScreen(SystemMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 330;
        this.imageHeight = 220;
        this.titleLabelX = 10;
        this.titleLabelY = 6;
        this.inventoryLabelY = 9999;
    }

    private Player player() {
        return minecraft == null ? null : minecraft.player;
    }

    private List<Integer> sellableSlots() {
        List<Integer> out = new ArrayList<>();
        Player p = player();
        if (p == null) return out;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty() && HerbPrices.priceOf(st) > 0) out.add(i);
        }
        return out;
    }

    private int sliderAmount() {
        if (sliderMax <= 1) return 1;
        return 1 + (int) Math.round(sliderValue * (sliderMax - 1));
    }

    private void setSliderAmount(int amount) {
        if (sliderMax <= 1) {
            sliderValue = 0;
            return;
        }
        int clamped = Math.max(1, Math.min(sliderMax, amount));
        sliderValue = (double) (clamped - 1) / (double) (sliderMax - 1);
    }

    @Override
    protected void init() {
        super.init();
        initTabs();
        switch (page) {
            case 0 -> initStatus();
            case 1 -> initSell();
            case 2 -> initBuy();
            case 3 -> initRealm();
            default -> initTasks();
        }
    }

    private void initTabs() {
        String[] names = {"状态", "出售", "购买", "境界", "任务"};
        int x = leftPos + 6;
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            Button b = Button.builder(Component.literal(names[i]), btn -> {
                page = idx;
                scroll = 0;
                rebuildWidgets();
            }).bounds(x + i * 63, topPos + 20, 60, 18).build();
            addRenderableWidget(b);
        }
    }

    private void initStatus() {
        int x = leftPos + 10;
        int y = topPos + 150;
        addRenderableWidget(Button.builder(Component.literal("全部卖出"), b -> {
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, SystemMenu.BUTTON_SELL_ALL);
            }
        }).bounds(x, y, 80, 20).build());
        addRenderableWidget(Button.builder(Component.literal("关闭"), b -> onClose())
                .bounds(x + 88, y, 60, 20).build());
    }

    private void initSell() {
        List<Integer> slots = sellableSlots();
        Player p = player();
        int x = leftPos + 10;
        int top = topPos + 44;

        for (int i = 0; i < MAX_ROWS; i++) {
            int idx = scroll + i;
            if (idx >= slots.size()) break;
            int slot = slots.get(idx);
            ItemStack st = p.getInventory().getItem(slot);
            int unit = HerbPrices.priceOf(st);
            String label = (slot == selected ? "▶ " : "  ") + st.getHoverName().getString()
                    + "  x" + st.getCount() + "   单价 " + unit;
            final int fSlot = slot;
            addRenderableWidget(Button.builder(Component.literal(label), b -> {
                selected = fSlot;
                ItemStack cur = player() == null ? ItemStack.EMPTY : player().getInventory().getItem(fSlot);
                sliderMax = Math.max(1, cur.getCount());
                setSliderAmount(sliderMax);
                rebuildWidgets();
            }).bounds(x, top + i * ROW_H, 306, 17).build());
        }

        int navY = top + MAX_ROWS * ROW_H + 1;
        if (scroll > 0) {
            addRenderableWidget(Button.builder(Component.literal("上页"), b -> {
                scroll = Math.max(0, scroll - MAX_ROWS);
                rebuildWidgets();
            }).bounds(x, navY, 44, 17).build());
        }
        if (slots.size() > scroll + MAX_ROWS) {
            addRenderableWidget(Button.builder(Component.literal("下页"), b -> {
                scroll += MAX_ROWS;
                rebuildWidgets();
            }).bounds(x + 48, navY, 44, 17).build());
        }

        // 数量滑块：不靠打字，JEI 抢不到输入
        int sliderY = topPos + 176;
        addRenderableWidget(new AbstractSliderButton(x, sliderY, 306, 18,
                Component.literal("数量 " + sliderAmount()), sliderValue) {
            @Override
            protected void updateMessage() {
                setMessage(Component.literal("数量 " + sliderAmount()));
            }

            @Override
            protected void applyValue() {
                sliderValue = this.value;
            }
        });

        int ctlY = topPos + 197;
        int bx = x;
        for (int n : new int[]{1, 10, 50, 100}) {
            final int amount = n;
            addRenderableWidget(Button.builder(Component.literal("" + amount), b -> {
                setSliderAmount(amount);
                rebuildWidgets();
            }).bounds(bx, ctlY, 36, 17).build());
            bx += 38;
        }
        addRenderableWidget(Button.builder(Component.literal("全部"), b -> {
            setSliderAmount(sliderMax);
            rebuildWidgets();
        }).bounds(bx, ctlY, 44, 17).build());
        bx += 46;

        addRenderableWidget(Button.builder(Component.literal("卖出选中"), b -> {
            if (selected >= 0) {
                SystemNetwork.sendToServer(new SystemNetwork.SellPacket(selected, sliderAmount()));
            }
        }).bounds(bx, ctlY, 90, 17).build());
    }

    private void initBuy() {
        List<ShopCatalog.Good> goods = ShopCatalog.goods();
        int x = leftPos + 10;
        int top = topPos + 44;
        for (int i = 0; i < MAX_ROWS && i < goods.size(); i++) {
            ShopCatalog.Good g = goods.get(i);
            addRenderableWidget(Button.builder(
                    Component.literal("  " + g.label() + "   " + g.price() + " 系统点/个"),
                    b -> SystemNetwork.sendToServer(
                            new SystemNetwork.ActionPacket(SystemNetwork.ActionPacket.BUY, g.itemId(), 1)))
                    .bounds(x, top + i * ROW_H, 306, 17).build());
        }
        int navY = top + MAX_ROWS * ROW_H + 2;
        addRenderableWidget(Button.builder(Component.literal("关掉页签重开可翻页（后续版本加）"), b -> {})
                .bounds(x, navY, 306, 17).build()).active = false;
    }

    private void initRealm() {
        int x = leftPos + 10;
        int y = topPos + 96;
        addRenderableWidget(Button.builder(
                Component.literal("升一小境界（" + SystemService.SUB_STAGE_COST + " 系统点）"),
                b -> SystemNetwork.sendToServer(new SystemNetwork.ActionPacket(
                        SystemNetwork.ActionPacket.SUB_STAGE, "", 0)))
                .bounds(x, y, 306, 20).build());

        addRenderableWidget(Button.builder(
                Component.literal("天道突破（" + SystemService.HEAVEN_COST + " 系统点）"),
                b -> SystemNetwork.sendToServer(new SystemNetwork.ActionPacket(
                        SystemNetwork.ActionPacket.HEAVEN, "", 0)))
                .bounds(x, y + 26, 306, 20).build());

        addRenderableWidget(Button.builder(Component.literal("关闭"), b -> onClose())
                .bounds(x, y + 56, 60, 18).build());
    }

    private void initTasks() {
        int x = leftPos + 10;
        int top = topPos + 44;
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            int done = menu.get(SystemMenu.DAY_CLAIMED + i);
            int prog = menu.get(SystemMenu.DAY_PROG + i);
            int target = menu.get(SystemMenu.DAY_TARGET + i);
            String label = "每日 " + (i + 1) + "：" + taskLabelOf(3 + i)
                    + "   " + prog + "/" + target + (done == 1 ? "  已领" : "");
            addRenderableWidget(Button.builder(Component.literal(label),
                            b -> SystemNetwork.sendToServer(new SystemNetwork.ActionPacket(
                                    SystemNetwork.ActionPacket.CLAIM_DAILY, "", idx)))
                    .bounds(x, top + i * ROW_H, 306, 17).build());
        }
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            int kind = menu.get(SystemMenu.REF_KIND + i);
            int prog = menu.get(SystemMenu.REF_PROG + i);
            int target = menu.get(SystemMenu.REF_TARGET + i);
            int done = menu.get(SystemMenu.REF_CLAIMED + i);
            String label = kind < 0 ? "悬赏 " + (i + 1) + "：点下面刷新"
                    : "悬赏 " + (i + 1) + "：" + taskLabelOf(kind) + "   " + prog + "/" + target
                    + (done == 1 ? "  已领" : "");
            addRenderableWidget(Button.builder(Component.literal(label),
                            b -> SystemNetwork.sendToServer(new SystemNetwork.ActionPacket(
                                    SystemNetwork.ActionPacket.CLAIM_REFRESH, "", idx)))
                    .bounds(x, top + (3 + i) * ROW_H, 306, 17).build());
        }
        int cool = menu.get(SystemMenu.REF_COOLDOWN);
        String roll = cool > 0 ? "刷新悬赏（冷却 " + cool + " 秒）" : "刷新悬赏（主动刷新）";
        addRenderableWidget(Button.builder(Component.literal(roll),
                        b -> SystemNetwork.sendToServer(new SystemNetwork.ActionPacket(
                                SystemNetwork.ActionPacket.ROLL_REFRESH, "", 0)))
                .bounds(x, top + 6 * ROW_H + 6, 160, 18).build());
    }

    private static String taskLabelOf(int slot) {
        return switch (slot) {
            case 3 -> "击杀 20 只";
            case 4 -> "采集 10 株";
            case 5 -> "卖出 20 份";
            case 0 -> "击杀";
            case 1 -> "采集";
            default -> "卖出";
        };
    }

    private void renderTasks(GuiGraphics g, int x) {
        g.drawString(font, "每日任务每天重置，给的点多；悬赏可主动刷新，给得少", x,
                topPos + 44 + 6 * ROW_H + 30, 0xFFAAAAAA);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xE8101018);
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + 2, 0xFF5B8DEF);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        int x = leftPos + 10;
        switch (page) {
            case 0 -> renderStatus(g, x);
            case 1 -> renderSell(g, x);
            case 2 -> renderBuy(g, x);
            case 3 -> renderRealm(g, x);
            default -> renderTasks(g, x);
        }
    }

    private void renderStatus(GuiGraphics g, int x) {
        int y = topPos + 44;
        long points = menu.getLong(SystemMenu.PTS_LO, SystemMenu.PTS_HI);
        long qi = menu.getLong(SystemMenu.QI_LO, SystemMenu.QI_HI);
        long maxQi = menu.getLong(SystemMenu.MAX_QI_LO, SystemMenu.MAX_QI_HI);
        long layer = menu.getLong(SystemMenu.LAYER_LO, SystemMenu.LAYER_HI);
        long gain = menu.getLong(SystemMenu.GAIN_LO, SystemMenu.GAIN_HI);
        String name = player() != null ? player().getGameProfile().getName() : "?";
        g.drawString(font, "道号：" + name, x, y, 0xFFFFFF);
        g.drawString(font, "境界：" + realmName(menu.get(SystemMenu.REALM)) + " · " + subName(menu.get(SystemMenu.SUB)), x, y + 16, 0xFFE0C060);
        g.drawString(font, "灵力：" + qi + " / " + maxQi + "   层数：" + layer, x, y + 32, 0xFF7FD0FF);
        g.drawString(font, "系统点：" + points, x, y + 48, 0xFF5BEF8B);
        g.drawString(font, gain > 0 ? "上次卖出获得 " + gain : "左上是页签，可以切到出售", x, y + 68, 0xFFAAAAAA);
    }

    private void renderSell(GuiGraphics g, int x) {
        if (sellableSlots().isEmpty()) {
            g.drawString(font, "背包里没有能回收的草药", x, topPos + 46, 0xFFAAAAAA);
            return;
        }
        int shown = Math.min(MAX_ROWS, Math.max(0, sellableSlots().size() - scroll));
        int hintY = topPos + 44 + shown * ROW_H + 2;
        if (selected >= 0) {
            ItemStack st = player() == null ? ItemStack.EMPTY : player().getInventory().getItem(selected);
            if (!st.isEmpty()) {
                long total = (long) HerbPrices.priceOf(st) * sliderAmount();
                g.drawString(font, "卖 " + sliderAmount() + " 个，得 " + total + " 点", x, hintY, 0xFF5BEF8B);
            }
        }
    }

    private void renderBuy(GuiGraphics g, int x) {
        g.drawString(font, "点一行买 1 个，系统点不够会提示", x, topPos + 44 + MAX_ROWS * ROW_H + 2, 0xFFAAAAAA);
    }

    private void renderRealm(GuiGraphics g, int x) {
        int y = topPos + 46;
        Realm realm = realmOf(menu.get(SystemMenu.REALM));
        g.drawString(font, "当前：" + realmName(menu.get(SystemMenu.REALM)) + " · " + subName(menu.get(SystemMenu.SUB)), x, y, 0xFFE0C060);
        g.drawString(font, "系统点：" + menu.getLong(SystemMenu.PTS_LO, SystemMenu.PTS_HI), x, y + 18, 0xFF5BEF8B);
        String tip;
        if (realm == Realm.QI_REFINING) {
            tip = "炼气圆满足够 50 万可天道筑基";
        } else if (realm == Realm.FOUNDATION_BUILDING) {
            tip = "筑基圆满足够 50 万可天道紫丹";
        } else {
            tip = "小境界每阶 10 万；天道突破只在炼气、筑基两关";
        }
        g.drawString(font, tip, x, y + 40, 0xFFAAAAAA);
    }

    private static Realm realmOf(int idx) {
        Realm[] all = Realm.values();
        return idx >= 0 && idx < all.length ? all[idx] : Realm.MORTAL;
    }

    private static String realmName(int idx) {
        Realm r = realmOf(idx);
        try {
            return r.displayName().getString();
        } catch (Throwable t) {
            return r.id();
        }
    }

    private static String subName(int idx) {
        return switch (idx) {
            case 0 -> "初期";
            case 1 -> "中期";
            case 2 -> "后期";
            case 3 -> "圆满";
            default -> "初期";
        };
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, this.title, this.titleLabelX, this.titleLabelY, 0xFFFFFF, false);
    }
}
