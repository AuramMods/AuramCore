package art.arcane.auram.mixin.silentsgems;

import art.arcane.auram.compat.silentsgems.SoulEggIndex;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraftforge.event.server.ServerStartingEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "net.silentchaos512.gems.soul.Soul$Events", remap = false)
abstract class SoulBuildMixin {
    @WrapMethod(method = "onServerAboutToStart")
    private static void auram$indexEggsDuringBuild(ServerStartingEvent event, Operation<Void> build) {
        SoulEggIndex.buildSouls(event, build);
    }
}
