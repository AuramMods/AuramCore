package art.arcane.auram.mixin.imperium;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "art.arcane.imperium.portable.PortableRohEndpoint", remap = false)
public interface AristocratPortableOwnerAccess {
    @Invoker("owner") ServerPlayer auram$owner();
}
