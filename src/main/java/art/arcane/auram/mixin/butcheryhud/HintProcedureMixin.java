package art.arcane.auram.mixin.butcheryhud;

import art.arcane.auram.client.butchery.HudHintRay;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = {
        "net.mcreator.butchery.procedures.SkinningknifehintoverlayProcedure",
        "net.mcreator.butchery.procedures.Cleaver_hint_conditionProcedure",
        "net.mcreator.butchery.procedures.HacksawhintoverlayProcedure",
        "net.mcreator.butchery.procedures.HammerhintoverlayProcedure",
        "net.mcreator.butchery.procedures.SalthintoverlayProcedure",
        "net.mcreator.butchery.procedures.WaterhintoverlayProcedure",
        "net.mcreator.butchery.procedures.SkinoverlayhintProcedure",
        "net.mcreator.butchery.procedures.RagskinrackhintoverlayProcedure"
}, remap = false)
abstract class HintProcedureMixin {
    @Redirect(method = "execute", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/level/Level;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
    private static BlockHitResult auram$reuseRay(Level level, ClipContext context, LevelAccessor world, Entity entity) {
        return HudHintRay.clip(level, context, entity);
    }
}
