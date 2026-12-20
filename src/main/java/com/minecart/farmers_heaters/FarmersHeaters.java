package com.minecart.farmers_heaters;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

// The value here should match an entry in the META-INF/mods.toml file
@Mod(FarmersHeaters.MODID)
public class FarmersHeaters {

    public static final String MODID = "farmers_heaters";

    public FarmersHeaters() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        AddonItems.ITEMS.register(modEventBus);
    }

    public static ResourceLocation modLoc(String key) {
        return new ResourceLocation(MODID, key);
    }
}
