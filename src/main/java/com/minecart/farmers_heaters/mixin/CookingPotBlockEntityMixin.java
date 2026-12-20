package com.minecart.farmers_heaters.mixin;

import com.minecart.farmers_heaters.AddonTags;
import com.minecart.farmers_heaters.mixin_interface.ICookingPotBlockEntity;
import com.minecart.farmers_heaters.mixin_interface.ISuperHeatable;
import com.minecart.farmers_heaters.mixin_interface.ISuperWithoutLevelHeatable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.Nameable;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.RecipeHolder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.wrapper.RecipeWrapper;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vectorwing.farmersdelight.common.block.entity.CookingPotBlockEntity;
import vectorwing.farmersdelight.common.block.entity.HeatableBlockEntity;
import vectorwing.farmersdelight.common.block.entity.SyncedBlockEntity;
import vectorwing.farmersdelight.common.crafting.CookingPotRecipe;

import java.util.Map;
import java.util.Optional;

// Class-level remap = false: this mixin targets a Farmer's Delight class, and most of its
// shadowed members / injected methods are FD-specific (literal names in both dev and prod).
// IMPORTANT: any @Inject targeting a Minecraft-inherited method (e.g. load, saveAdditional)
// MUST set remap = true individually to override this class-level default — otherwise mixin
// looks for the literal MC name in production where it's been SRG-renamed (m_142466_, etc.).
@Mixin(value = CookingPotBlockEntity.class, remap = false)
public abstract class CookingPotBlockEntityMixin extends SyncedBlockEntity implements HeatableBlockEntity, Nameable, RecipeHolder, ICookingPotBlockEntity, ISuperWithoutLevelHeatable {

    @Shadow private int cookTime;
    @Shadow private int cookTimeTotal;
    @Shadow private ItemStack mealContainerStack;
    @Shadow @Final private ItemStackHandler inventory;
    @Shadow @Final public static Map<Item, Item> INGREDIENT_REMAINDER_OVERRIDES;

    @Shadow protected abstract void ejectIngredientRemainder(ItemStack remainderStack);
    @Shadow protected abstract boolean hasInput();
    @Shadow protected abstract boolean canCook(CookingPotRecipe recipe);

    // 1.20.1: Returns Optional<CookingPotRecipe> directly
    @Shadow protected abstract Optional<CookingPotRecipe> getMatchingRecipe(RecipeWrapper inventoryWrapper);

    @Shadow public abstract ItemStack getMeal();
    @Shadow protected abstract boolean doesMealHaveContainer(ItemStack meal);
    @Shadow protected abstract void moveMealToOutput();
    @Shadow protected abstract void useStoredContainersOnMeal();

    public CookingPotBlockEntityMixin(BlockEntityType<?> tileEntityTypeIn, BlockPos pos, BlockState state) {
        super(tileEntityTypeIn, pos, state);
    }

    @Unique
    private int soulCookTime;

    @Unique
    private ResourceLocation farmers_heaters$progressRecipe;

    // load() and saveAdditional() are inherited Minecraft methods. FD's override gets the
    // parent's SRG name (m_142466_ / m_183515_) in production, so remap = true is REQUIRED
    // to override the class-level remap = false above.
    @Inject(method = "load", at = @At(value = "TAIL"), remap = true)
    public void load(CompoundTag compound, CallbackInfo info) {
        this.soulCookTime = Math.max(0, compound.getInt("SoulCookTime"));
        farmers_heaters$progressRecipe = compound.contains("FarmersHeatersRecipe")
                ? ResourceLocation.tryParse(compound.getString("FarmersHeatersRecipe")) : null;
    }

    @Inject(method = "saveAdditional", at = @At(value = "TAIL"), remap = true)
    public void saveAdditional(CompoundTag compound, CallbackInfo info) {
        compound.putInt("SoulCookTime", this.soulCookTime);
        if (farmers_heaters$progressRecipe != null && (cookTime > 0 || soulCookTime > 0)) {
            compound.putString("FarmersHeatersRecipe", farmers_heaters$progressRecipe.toString());
        }
    }

    @Inject(method = "cookingTick", at = @At("HEAD"), cancellable = true, remap = false)
    private static void farmers_heaters$cookingTick(Level level, BlockPos pos, BlockState state, CookingPotBlockEntity cookingPot, CallbackInfo ci) {
        ((ICookingPotBlockEntity) cookingPot).cook(level, pos, state);
        ci.cancel();
    }

    @Unique
    public void cook(Level level, BlockPos pos, BlockState state) {
        int oldCookTime = cookTime;
        int oldSoulCookTime = soulCookTime;
        boolean cooking = false;
        boolean didInventoryChange = false;
        if (hasInput()) {
            var match = getMatchingRecipe(new RecipeWrapper(inventory));
            if (match.isPresent()) {
                CookingPotRecipe recipe = match.get();
                ResourceLocation recipeId = recipe.getId();
                if (farmers_heaters$progressRecipe != null && !recipeId.equals(farmers_heaters$progressRecipe)) {
                    cookTime = 0;
                    soulCookTime = 0;
                }
                farmers_heaters$progressRecipe = recipeId;
                boolean soul = recipe.getResultItem(level.registryAccess()).is(AddonTags.Items.NETHER_FOOD);
                boolean hot = soul ? isSuperHeated() : isHeated(level, pos);
                if (hot && canCook(recipe)) {
                    cooking = true;
                    cookTimeTotal = recipe.getCookTime();
                    cookTime = soul ? Mth.clamp(cookTime - 2, 0, cookTimeTotal) : cookTime + 1;
                    soulCookTime = soul ? soulCookTime + 1 : Mth.clamp(soulCookTime - 2, 0, cookTimeTotal);
                    if ((soul ? soulCookTime : cookTime) >= cookTimeTotal) {
                        didInventoryChange = finishCooking(match.get());
                        int nextTime = didInventoryChange ? 0 : cookTimeTotal;
                        if (soul) soulCookTime = nextTime;
                        else cookTime = nextTime;
                    }
                }
            }
        }
        if (!cooking) {
            cookTime = Mth.clamp(cookTime - 2, 0, cookTimeTotal);
            soulCookTime = Mth.clamp(soulCookTime - 2, 0, cookTimeTotal);
        }

        ItemStack mealStack = getMeal();
        ItemStack output = inventory.getStackInSlot(8);
        if (!mealStack.isEmpty() && (output.isEmpty() ||
                (ItemStack.isSameItemSameTags(mealStack, output) && output.getCount() < output.getMaxStackSize()))) {
            int before = mealStack.getCount();
            if (!doesMealHaveContainer(mealStack)) {
                moveMealToOutput();
            } else if (!inventory.getStackInSlot(7).isEmpty()) {
                useStoredContainersOnMeal();
            }
            didInventoryChange |= getMeal().getCount() != before;
        }

        if (didInventoryChange) {
            inventoryChanged();
        } else if (oldCookTime != cookTime || oldSoulCookTime != soulCookTime) {
            setChanged();
        }
    }

    @Unique
    private boolean finishCooking(CookingPotRecipe match) {
        CookingPotRecipe recipe = match;
        ItemStack result = recipe.assemble(new RecipeWrapper(inventory), level.registryAccess());
        ItemStack stored = inventory.getStackInSlot(6);
        // The assembled meal can differ from the recipe preview. Check it before spending ingredients.
        if (result.isEmpty() || result.getCount() > result.getMaxStackSize() - stored.getCount()) {
            return false;
        }
        if (stored.isEmpty()) {
            inventory.setStackInSlot(6, result.copy());
        } else if (ItemStack.isSameItemSameTags(stored, result)) {
            stored.grow(result.getCount());
        } else {
            return false;
        }

        mealContainerStack = recipe.getOutputContainer();
        ((CookingPotBlockEntity) (Object) this).setRecipeUsed(match);
        for (int i = 0; i < 6; i++) {
            ItemStack ingredient = inventory.getStackInSlot(i);
            if (ingredient.isEmpty()) continue;
            if (ingredient.hasCraftingRemainingItem()) {
                ejectIngredientRemainder(ingredient.getCraftingRemainingItem());
            } else if (INGREDIENT_REMAINDER_OVERRIDES.containsKey(ingredient.getItem())) {
                ejectIngredientRemainder(INGREDIENT_REMAINDER_OVERRIDES.get(ingredient.getItem()).getDefaultInstance());
            }
            ingredient.shrink(1);
        }
        return true;
    }

    /**
     * @author Farmers Heaters
     * @reason Sync soul cooking progress alongside regular progress and duration.
     */
    @Overwrite(remap = false)
    private ContainerData createIntArray() {
        return new ContainerData() {
            public int get(int index) {
                int ret;
                switch (index) {
                    case 0 -> ret = cookTime;
                    case 1 -> ret = cookTimeTotal;
                    case 2 -> ret = soulCookTime;
                    default -> ret = 0;
                }
                return ret;
            }
            public void set(int index, int value) {
                switch (index) {
                    case 0 -> cookTime = value;
                    case 1 -> cookTimeTotal = value;
                    case 2 -> soulCookTime = value;
                }
            }
            public int getCount() {
                return 3;
            }
        };
    }

    @Unique
    public boolean isSuperHeated() {
        return this.level != null && ((ISuperHeatable) this).isSuperHeated(this.level, this.worldPosition);
    }
}
