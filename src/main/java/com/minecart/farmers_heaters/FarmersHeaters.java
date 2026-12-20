package com.minecart.farmers_heaters;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(FarmersHeaters.MODID)
public class FarmersHeaters {

    public static final String MODID = "farmers_heaters";

    public FarmersHeaters(IEventBus modEventBus) {
        AddonItems.ITEMS.register(modEventBus);
    }

    public static ResourceLocation modLoc(String key) {
        return ResourceLocation.fromNamespaceAndPath(FarmersHeaters.MODID, key);
    }
}
