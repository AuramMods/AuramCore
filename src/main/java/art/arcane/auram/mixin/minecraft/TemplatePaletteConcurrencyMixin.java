package art.arcane.auram.mixin.minecraft;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;

import java.util.List;

@Mixin(StructureTemplate.Palette.class)
public abstract class TemplatePaletteConcurrencyMixin {
    @WrapMethod(method = "blocks(Lnet/minecraft/world/level/block/Block;)Ljava/util/List;")
    private List<StructureTemplate.StructureBlockInfo> auram$cachedBlocks(Block block,
            Operation<List<StructureTemplate.StructureBlockInfo>> original) {
        synchronized (this) {
            return original.call(block);
        }
    }
}
