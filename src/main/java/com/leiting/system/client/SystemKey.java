package com.leiting.system.client;

import com.leiting.system.network.SystemNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * 只管「每帧检查按键有没有被按」。
 * 按键的注册在 ClientSetup 里（那是模组总线的事），这里挂通用总线。
 */
@Mod.EventBusSubscriber(modid = "xiaoxiang_system", value = Dist.CLIENT)
public final class SystemKey {
    public static final String CATEGORY = "key.categories.xiaoxiang_system";

    public static final KeyMapping OPEN = new KeyMapping(
            "key.xiaoxiang_system.open",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_RIGHT_BRACKET,
            CATEGORY);

    private SystemKey() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        while (OPEN.consumeClick()) {
            SystemNetwork.sendToServer(new SystemNetwork.OpenSystemPacket());
        }
    }
}
