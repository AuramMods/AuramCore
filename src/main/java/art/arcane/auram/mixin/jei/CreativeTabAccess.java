package art.arcane.auram.mixin.jei;

import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

@Mixin(CreativeModeTab.class)
public interface CreativeTabAccess {
    @Accessor("displayItemsGenerator") CreativeModeTab.DisplayItemsGenerator auram$generator();
    @Accessor("displayItems") Collection<ItemStack> auram$display();
    @Accessor("displayItems") void auram$display(Collection<ItemStack> items);
    @Accessor("displayItemsSearchTab") Set<ItemStack> auram$search();
    @Accessor("displayItemsSearchTab") void auram$search(Set<ItemStack> items);
    @Accessor("searchTreeBuilder") Consumer<List<ItemStack>> auram$tree();
    @Accessor("searchTreeBuilder") void auram$tree(Consumer<List<ItemStack>> builder);
}
