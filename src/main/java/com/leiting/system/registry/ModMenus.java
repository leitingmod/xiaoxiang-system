package com.leiting.system.registry;

import com.leiting.system.menu.SystemMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> REG =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, "xiaoxiang_system");

    public static final RegistryObject<MenuType<SystemMenu>> SYSTEM =
            REG.register("system", () -> IForgeMenuType.create(
                    (id, inv, buf) -> new SystemMenu(id, inv)));

    private ModMenus() {}
}
