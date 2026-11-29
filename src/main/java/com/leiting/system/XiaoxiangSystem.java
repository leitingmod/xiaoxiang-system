package com.leiting.system;

import com.leiting.system.network.SystemNetwork;
import com.leiting.system.registry.ModMenus;
import com.mojang.logging.LogUtils;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(XiaoxiangSystem.MODID)
public class XiaoxiangSystem {
    public static final String MODID = "xiaoxiang_system";
    private static final Logger LOGGER = LogUtils.getLogger();

    public XiaoxiangSystem() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModMenus.REG.register(modBus);
        SystemNetwork.register();
        LOGGER.info("小翔的修仙世界 · 系统附属 已加载");
    }
}
