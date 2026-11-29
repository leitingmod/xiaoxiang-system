package com.leiting.system;

import com.leiting.system.network.SystemNetwork;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 备用入口：按键万一被别的模组界面挡住，还能用指令打开。 */
@Mod.EventBusSubscriber(modid = "xiaoxiang_system")
public final class SystemCommands {
    private SystemCommands() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("system")
                .executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    SystemNetwork.open(player);
                    return 1;
                }));
    }
}
