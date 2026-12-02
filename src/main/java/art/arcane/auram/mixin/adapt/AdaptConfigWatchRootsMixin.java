package art.arcane.auram.mixin.adapt;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(targets = "art.arcane.adapt.util.config.ConfigHotload", remap = false)
abstract class AdaptConfigWatchRootsMixin {
    @ModifyArg(method = "start", at = @At(value = "INVOKE", target =
            "Lart/arcane/adapt/util/arcane/volmlib/util/hotload/ConfigHotloadEngine;configure(JJLjava/util/Collection;Ljava/util/Collection;)V"),
            index = 3, require = 0)
    private Collection<File> auram$watchEachTreeOnce(Collection<File> directories) {
        Set<Path> watched = new HashSet<>();
        for (File directory : directories) watched.add(directory.toPath().toAbsolutePath());
        return directories.stream()
                .filter(directory -> auram$needsOwnWatch(directory.toPath().toAbsolutePath(), watched))
                .toList();
    }

    @Unique
    private static boolean auram$needsOwnWatch(Path directory, Set<Path> watched) {
        // FolderWatcher covers normal descendants, including when it falls back to a recursive scan.
        // Keep existing explicit roots for paths that its scan skips.
        for (Path path = directory; path.getParent() != null; path = path.getParent()) {
            if (Files.isSymbolicLink(path) || path.getFileName().toString().startsWith(".")) return true;
            if (watched.contains(path.getParent())) return Files.isSymbolicLink(path.getParent());
        }
        return true;
    }
}
