package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.BetterSnowyBiomeFills;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.timers.FunctionCallback;
import net.minecraft.world.level.timers.TimerQueue;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(FunctionCallback.class)
public abstract class BetterSnowyCallbackMixin {
    @Shadow @Final private ResourceLocation functionId;

    @WrapMethod(method = "handle(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/world/level/timers/TimerQueue;J)V")
    private void auram$captureSnowyBatch(MinecraftServer server, TimerQueue<MinecraftServer> events, long time,
                                        Operation<Void> original) {
        if (!BetterSnowyBiomeFills.isBatch(functionId)) {
            original.call(server, events, time);
            return;
        }
        boolean previous = BetterSnowyBiomeFills.capturing();
        BetterSnowyBiomeFills.capture(true);
        try {
            original.call(server, events, time);
        } finally {
            BetterSnowyBiomeFills.capture(previous);
        }
    }
}
