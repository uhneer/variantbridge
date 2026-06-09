package dev.nonprofit.variantbridge.mixin;

import dev.nonprofit.variantbridge.VariantBridge;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.Ingredient;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.entry.RegistryEntryList;
import net.minecraft.registry.tag.TagKey;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Makes every recipe ingredient that accepts a "stock" item ALSO accept that item's variants,
 * per the {@link VariantBridge} config. Two entry points cover all standard recipe matching:
 *
 * <ul>
 *   <li>{@code test(ItemStack)} — used by shaped recipes (and most custom recipes) per slot.</li>
 *   <li>{@code acceptsItem(RegistryEntry)} — used by the shapeless {@code RecipeMatcher}.</li>
 * </ul>
 *
 * Both handlers read the ingredient's raw {@code entries} field directly (via {@link Shadow}) to
 * answer "does this ingredient want the stock item?", so they never call back into the patched
 * methods (no recursion) and never see another mod's added entries. They only ever
 * {@code setReturnValue(true)} — they can't break an existing match. Any unexpected error is
 * swallowed so matching falls through to vanilla behaviour.
 */
@Mixin(Ingredient.class)
public abstract class IngredientMixin {

    @Shadow @Final private RegistryEntryList<Item> entries;

    @Inject(method = "test(Lnet/minecraft/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void variantbridge$acceptVariantStack(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (stack == null || stack.isEmpty()) return;
        try {
            for (VariantBridge.Mapping m : VariantBridge.mappings()) {
                if (!this.entries.contains(m.stockEntry())) continue;   // this slot doesn't want the stock item
                for (TagKey<Item> tag : m.variantTags()) {
                    if (stack.isIn(tag)) {                               // ...but the stack is a variant of it
                        cir.setReturnValue(true);
                        return;
                    }
                }
            }
        } catch (Throwable ignored) {
            // tags somehow unbound / unexpected state — let vanilla handle it
        }
    }

    @Inject(method = "acceptsItem", at = @At("HEAD"), cancellable = true)
    private void variantbridge$acceptVariantEntry(RegistryEntry<Item> candidate, CallbackInfoReturnable<Boolean> cir) {
        if (candidate == null) return;
        try {
            for (VariantBridge.Mapping m : VariantBridge.mappings()) {
                if (!this.entries.contains(m.stockEntry())) continue;
                for (TagKey<Item> tag : m.variantTags()) {
                    if (candidate.isIn(tag)) {
                        cir.setReturnValue(true);
                        return;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }
}
