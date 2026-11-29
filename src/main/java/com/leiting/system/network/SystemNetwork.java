package com.leiting.system.network;

import com.leiting.system.menu.SystemMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** 客户端和服务端之间的两个小包：开界面、卖东西。 */
public final class SystemNetwork {

    private static final String VERSION = "2";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("xiaoxiang_system", "main"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    private SystemNetwork() {}

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(OpenSystemPacket.class, id++)
                .encoder(OpenSystemPacket::encode)
                .decoder(OpenSystemPacket::decode)
                .consumerMainThread(OpenSystemPacket::handle)
                .add();

        CHANNEL.messageBuilder(ActionPacket.class, id++)
                .encoder(ActionPacket::encode)
                .decoder(ActionPacket::decode)
                .consumerMainThread(ActionPacket::handle)
                .add();

        CHANNEL.messageBuilder(SellPacket.class, id++)
                .encoder(SellPacket::encode)
                .decoder(SellPacket::decode)
                .consumerMainThread(SellPacket::handle)
                .add();
    }

    public static void sendToServer(Object packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void open(ServerPlayer player) {
        player.openMenu(new net.minecraft.world.SimpleMenuProvider(
                (mid, inv, p) -> new SystemMenu(mid, inv, p),
                Component.literal("系统")));
    }

    /** 空包：只要一个打开界面的信号。 */
    public static final class OpenSystemPacket {
        public OpenSystemPacket() {}

        public static void encode(OpenSystemPacket msg, FriendlyByteBuf buf) {}

        public static OpenSystemPacket decode(FriendlyByteBuf buf) {
            return new OpenSystemPacket();
        }

        public void handle(java.util.function.Supplier<net.minecraftforge.network.NetworkEvent.Context> ctx) {
            var context = ctx.get();
            context.enqueueWork(() -> {
                ServerPlayer player = context.getSender();
                if (player != null) open(player);
            });
            context.setPacketHandled(true);
        }
    }

    /** 通用动作：买东西 / 升小境界 / 天道突破。 */
    public static final class ActionPacket {
        public static final int BUY = 0;
        public static final int SUB_STAGE = 1;
        public static final int HEAVEN = 2;
        public static final int CLAIM_DAILY = 3;
        public static final int CLAIM_REFRESH = 4;
        public static final int ROLL_REFRESH = 5;

        public final int type;
        public final String itemId;
        public final int count;

        public ActionPacket(int type, String itemId, int count) {
            this.type = type;
            this.itemId = itemId == null ? "" : itemId;
            this.count = count;
        }

        public static void encode(ActionPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.type);
            buf.writeUtf(msg.itemId, 64);
            buf.writeVarInt(msg.count);
        }

        public static ActionPacket decode(FriendlyByteBuf buf) {
            return new ActionPacket(buf.readVarInt(), buf.readUtf(64), buf.readVarInt());
        }

        public void handle(java.util.function.Supplier<net.minecraftforge.network.NetworkEvent.Context> ctx) {
            var context = ctx.get();
            context.enqueueWork(() -> {
                ServerPlayer player = context.getSender();
                if (player == null) return;
                switch (type) {
                    case BUY -> com.leiting.system.shop.SystemService.buy(player, itemId, count);
                    case SUB_STAGE -> com.leiting.system.shop.SystemService.upgradeSubStage(player);
                    case HEAVEN -> com.leiting.system.shop.SystemService.heavenBreakthrough(player);
                    case CLAIM_DAILY -> com.leiting.system.task.Tasks.claimDaily(player, count);
                    case CLAIM_REFRESH -> com.leiting.system.task.Tasks.claimRefresh(player, count);
                    case ROLL_REFRESH -> com.leiting.system.task.Tasks.rollRefresh(player);
                    default -> { }
                }
            });
            context.setPacketHandled(true);
        }
    }

    /** 卖东西：指定背包槽位和个数。 */
    public static final class SellPacket {
        public final int slot;
        public final int count;

        public SellPacket(int slot, int count) {
            this.slot = slot;
            this.count = count;
        }

        public static void encode(SellPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.slot);
            buf.writeVarInt(msg.count);
        }

        public static SellPacket decode(FriendlyByteBuf buf) {
            return new SellPacket(buf.readVarInt(), buf.readVarInt());
        }

        public void handle(java.util.function.Supplier<net.minecraftforge.network.NetworkEvent.Context> ctx) {
            var context = ctx.get();
            context.enqueueWork(() -> {
                ServerPlayer player = context.getSender();
                if (player != null) {
                    SystemMenu.sellFromSlot(player, slot, count);
                }
            });
            context.setPacketHandled(true);
        }
    }
}
