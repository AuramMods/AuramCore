package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.CreativeCategoryContents;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.common.ForgeHooks;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = ForgeHooks.class, remap = false)
abstract class CreativeTabEntriesMixin {
    @WrapMethod(method = "onCreativeModeTabBuildContents")
    private static void auram$shareEntries(CreativeModeTab tab, ResourceKey<CreativeModeTab> key,
            CreativeModeTab.DisplayItemsGenerator generator, CreativeModeTab.ItemDisplayParameters params,
            CreativeModeTab.Output output, Operation<Void> original) {
        CreativeCategoryContents.populate(tab, generator, params, output,
                (base, destination) -> original.call(tab, key, base, params, destination));
    }
}
