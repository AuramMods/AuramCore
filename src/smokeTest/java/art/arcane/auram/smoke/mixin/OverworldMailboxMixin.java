package art.arcane.auram.smoke.mixin;

import art.arcane.auram.smoke.WorldgenMailboxProbe;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.thread.ProcessorMailbox;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.concurrent.Executor;

@Mixin(ChunkMap.class)
public abstract class OverworldMailboxMixin {
    @Shadow @Final private ServerLevel level;

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/util/thread/ProcessorMailbox;create(Ljava/util/concurrent/Executor;Ljava/lang/String;)Lnet/minecraft/util/thread/ProcessorMailbox;"))
    private ProcessorMailbox<Runnable> auramSmoke$observeOverworld(Executor executor, String name,
                                                                  Operation<ProcessorMailbox<Runnable>> original) {
        var mailbox = original.call(executor, name);
        if (WorldgenMailboxProbe.ENABLED && "worldgen".equals(name) && level.dimension() == Level.OVERWORLD) {
            WorldgenMailboxProbe.observe(mailbox);
        }
        return mailbox;
    }
}
