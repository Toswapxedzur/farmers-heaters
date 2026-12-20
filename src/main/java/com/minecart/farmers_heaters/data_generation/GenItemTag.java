package com.minecart.farmers_heaters.data_generation;

import com.minecart.farmers_heaters.FarmersHeaters;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraftforge.common.data.ExistingFileHelper;

import java.util.concurrent.CompletableFuture;

// The hand-written nether_food tag uses optional My Nether's Delight entries.
public class GenItemTag extends ItemTagsProvider {
    public GenItemTag(PackOutput output,
                      CompletableFuture<HolderLookup.Provider> lookupProvider,
                      CompletableFuture<TagLookup<net.minecraft.world.level.block.Block>> blockTags,
                      ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, blockTags, FarmersHeaters.MODID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        // Intentionally empty. Hand-written nether_food.json provides the optional entries.
    }
}
