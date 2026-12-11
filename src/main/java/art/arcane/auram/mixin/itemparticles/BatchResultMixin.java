package art.arcane.auram.mixin.itemparticles;

import art.arcane.auram.client.particles.ItemBatchCompletion;
import net.lopymine.itp.family.generation.batch.BatchResult;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

@Pseudo
@Mixin(value = BatchResult.class, remap = false)
abstract class BatchResultMixin implements ItemBatchCompletion {
    @Unique private final CountDownLatch auram$completed = new CountDownLatch(1);

    @Inject(method = "complete", at = @At("RETURN"))
    private void auram$signal(Object value, CallbackInfo ci) {
        auram$completed.countDown();
    }

    @Override
    public boolean auram$await() throws InterruptedException {
        var client = Minecraft.getInstance();
        var level = client.level;
        while (level != null && client.level == level && client.isRunning()) {
            if (auram$completed.await(1, TimeUnit.SECONDS)) return true;
        }
        return auram$completed.getCount() == 0;
    }
}
