package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.client.render.SkyColorCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ClientLevel.class)
abstract class SkyColorMixin {
    @Redirect(method = "lambda$getSkyColor$11(Lnet/minecraft/world/level/biome/BiomeManager;III)Lnet/minecraft/world/phys/Vec3;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;fromRGB24(I)Lnet/minecraft/world/phys/Vec3;"), require = 1)
    private static Vec3 auram$reuseSkyColor(int packed) {
        return SkyColorCache.fromRgb(packed);
    }
}
