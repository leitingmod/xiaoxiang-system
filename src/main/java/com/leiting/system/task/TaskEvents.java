package com.leiting.system.task;

import com.leiting.system.points.SystemPoints;
import com.leiting.system.shop.HerbPrices;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 给任务记数。只在服务端算。 */
@Mod.EventBusSubscriber(modid = "xiaoxiang_system")
public final class TaskEvents {
    private TaskEvents() {}

    @SubscribeEvent
    public static void onKill(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof Player player)) return;
        if (player.level().isClientSide) return;
        SystemPoints.Data d = SystemPoints.data(player);
        if (d != null) d.kills++;
    }

    @SubscribeEvent
    public static void onPickup(PlayerEvent.ItemPickupEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;
        if (HerbPrices.priceOf(event.getStack()) <= 0) return;
        SystemPoints.Data d = SystemPoints.data(player);
        if (d != null) d.herbsPicked += event.getStack().getCount();
    }
}
