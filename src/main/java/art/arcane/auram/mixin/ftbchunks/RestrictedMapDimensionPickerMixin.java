package art.arcane.auram.mixin.ftbchunks;

import art.arcane.auram.map.DimensionMapPolicy;
import art.arcane.auram.map.client.FtbDimensionMenu;
import art.arcane.auram.map.client.FtbDimensionVisits;
import dev.ftb.mods.ftbchunks.client.gui.LargeMapScreen;
import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftblibrary.ui.BaseScreen;
import dev.ftb.mods.ftblibrary.ui.Button;
import dev.ftb.mods.ftblibrary.ui.input.MouseButton;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Comparator;
import java.util.List;

@Mixin(value = LargeMapScreen.class, remap = false)
abstract class RestrictedMapDimensionPickerMixin extends BaseScreen {
    @Shadow MapDimension dimension;
    @Shadow private Button dimensionButton;
    @Shadow private boolean movedToPlayer;

    @Inject(method = "openMap", at = @At("HEAD"), cancellable = true)
    private static void auram$blockRestrictedMapShortcut(CallbackInfo ci) {
        if (DimensionMapPolicy.blocked(Minecraft.getInstance().level)) ci.cancel();
    }

    @Inject(method = "cycleVisibleDimension", at = @At("HEAD"), cancellable = true)
    private void auram$openDimensionMenu(MouseButton button, CallbackInfo ci) {
        ci.cancel();
        if (!button.isLeft() && !button.isRight()) return;

        var manager = dimension.getManager();
        var level = Minecraft.getInstance().level;
        var liveDimension = level == null ? null : level.dimension();
        List<MapDimension> candidates;
        synchronized (manager) {
            candidates = List.copyOf(manager.getDimensions().values());
        }
        var options = candidates.stream()
                .filter(map -> !DimensionMapPolicy.blocked(map.dimension))
                .filter(map -> map.dimension.equals(liveDimension) || FtbDimensionVisits.hasVisited(map.directory))
                .sorted(Comparator.comparing(map -> map.dimension.location()))
                .toList();
        if (!options.isEmpty()) {
            pushModalPanel(new FtbDimensionMenu(this, dimensionButton, options, dimension, this::auram$selectDimension));
        }
    }

    @Unique
    private void auram$selectDimension(MapDimension selected) {
        if (dimension != selected) {
            dimension = selected;
            refreshWidgets();
            movedToPlayer = false;
        }
    }

    @Inject(method = "mousePressed", at = @At("HEAD"), cancellable = true)
    private void auram$dismissDimensionMenu(MouseButton button, CallbackInfoReturnable<Boolean> result) {
        if (getContextMenu().orElse(null) instanceof FtbDimensionMenu menu && !menu.isMouseOver()) {
            closeModalPanel(menu);
            result.setReturnValue(true);
        }
    }
}
