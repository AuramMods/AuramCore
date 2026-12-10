package art.arcane.auram.mixin.weather;

import art.arcane.auram.client.performance.AmbientBlockScan;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import java.lang.ref.WeakReference;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.function.Consumer;

@Pseudo
@Mixin(targets = "org.orecruncher.dsurround.processing.scanner.SystemsScanner", remap = false)
abstract class AmbientSystemsMixin implements AmbientBlockScan.Owner {
    @Shadow protected abstract void processIfEnabled(boolean clearDisabled, Consumer<AmbientEffectAccess> callback);
    @Unique private AmbientBlockScan auram$scan = new AmbientBlockScan();

    @Unique private WeakReference<ClientLevel> auram$world = new WeakReference<>(null);

    @Inject(method = "tick", at = @At("HEAD"))
    private void auram$worldChanged(CallbackInfo ci) {
        var level = Minecraft.getInstance().level;
        if (auram$world.get() != level) {
            auram$scan = new AmbientBlockScan();
            auram$world = new WeakReference<>(level);
        }
    }

    @Override
    public void auram$move(AmbientBlockScan.Bounds from, AmbientBlockScan.Bounds to) {
        auram$scan.move(from, to);
    }

    @Inject(method = "resetFullScan", at = @At("HEAD"))
    private void auram$reset(CallbackInfo ci) { auram$scan = new AmbientBlockScan(); }

    @Inject(method = "tick", at = @At("RETURN"))
    private void auram$apply(CallbackInfo ci) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        auram$scan.pump((pos, entering) -> {
            if (level.isOutsideBuildHeight(pos)) return;
            var state = level.getBlockState(pos);
            processIfEnabled(false, effect -> {
                if (entering) effect.auram$enter(level, state, pos);
                else effect.auram$leave(level, state, pos);
            });
        });
    }
}
