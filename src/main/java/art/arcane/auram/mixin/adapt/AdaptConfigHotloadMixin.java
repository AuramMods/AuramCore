package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.AdaptLog;
import art.arcane.adapt.util.arcane.volmlib.util.hotload.ConfigHotloadEngine.StableContentSnapshot;
import art.arcane.adapt.util.config.ConfigHotload;
import art.arcane.auram.compat.adapt.AdaptManualReload;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Mixin(value = ConfigHotload.class, remap = false)
abstract class AdaptConfigHotloadMixin implements AdaptManualReload {
    @Shadow private List<File> listKnownConfigFiles() { throw new AssertionError(); }
    @Shadow private String readFileContent(File file) { throw new AssertionError(); }
    @Shadow private String normalizeContent(String raw) { throw new AssertionError(); }
    @Shadow private int hotloadPriority(StableContentSnapshot snapshot) { throw new AssertionError(); }
    @Shadow private boolean applyConfigChange(StableContentSnapshot snapshot) { throw new AssertionError(); }
    @Shadow private void refreshOpenAdaptGuis() { throw new AssertionError(); }

    // Keep the file paths for /adapt reload. Cancel before directory watching, workers and the polling ticker are set up.
    @Inject(method = "start", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER,
            target = "Lart/arcane/adapt/util/config/ConfigHotload;localeLanguageFolder:Ljava/io/File;"), cancellable = true)
    private void auram$skipWatcherStartup(CallbackInfo ci) {
        ci.cancel();
    }

    @Inject(method = "queueConfigPoll", at = @At("HEAD"), cancellable = true)
    private void auram$skipPollingTrigger(CallbackInfo ci) {
        ci.cancel();
    }

    @Override
    public Result auram$reloadConfigFiles() {
        List<File> rejected = new ArrayList<>();
        List<StableContentSnapshot> snapshots = new ArrayList<>();
        for (File file : listKnownConfigFiles()) {
            try {
                String content = readFileContent(file);
                if (content != null) {
                    snapshots.add(new StableContentSnapshot(file, "manual", normalizeContent(content), 0));
                }
            } catch (UncheckedIOException exception) {
                AdaptLog.error(exception);
                rejected.add(file);
            }
        }
        snapshots.sort(Comparator.comparingInt(this::hotloadPriority)
                .thenComparing(snapshot -> snapshot.file().getAbsolutePath()));
        int applied = 0;
        for (var snapshot : snapshots) {
            if (applyConfigChange(snapshot)) {
                applied++;
            } else {
                rejected.add(snapshot.file());
            }
        }
        if (applied > 0) refreshOpenAdaptGuis();
        return new Result(applied, List.copyOf(rejected));
    }
}
