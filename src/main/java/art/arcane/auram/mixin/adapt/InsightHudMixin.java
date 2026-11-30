package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.api.insight.InsightBond;
import art.arcane.adapt.client.insight.InsightHud;
import art.arcane.adapt.client.insight.InsightSettings;
import art.arcane.adapt.client.protocol.ServerFrame.InsightMarks.Mark;
import art.arcane.adapt.client.protocol.ServerFrame.InsightTarget;
import art.arcane.adapt.client.ui.UiCamera;
import art.arcane.adapt.client.ui.UiDraw;
import art.arcane.adapt.client.ui.UiEntityPose;
import art.arcane.adapt.client.ui.UiScreenPoint;
import art.arcane.auram.client.adapt.InsightEntityBars;
import art.arcane.auram.client.adapt.InsightVisibility;
import art.arcane.auram.compat.adapt.InsightRanks;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;

@Mixin(value = InsightHud.class, remap = false)
abstract class InsightHudMixin {
    @Shadow @Final private InsightSettings settings;
    @Shadow private void drawMark(UiDraw draw, UiCamera camera, Mark mark, float partialTick, double scale) {
        throw new AssertionError();
    }

    @Unique private final InsightEntityBars auram$bars = new InsightEntityBars();

    @ModifyExpressionValue(method = "draw", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/insight/InsightState;active()Z"))
    private boolean auram$requireInsight(boolean active) {
        return InsightVisibility.rank() >= InsightRanks.HEALTH;
    }

    @ModifyExpressionValue(method = "draw", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/insight/InsightSettings;showMarks()Z"))
    private boolean auram$replaceServerMarks(boolean configured) {
        // The server's marks disappear with the inspected target. Nearby bars use tracked entities instead.
        return false;
    }

    @WrapOperation(method = "draw", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/insight/InsightHud;drawTarget(Lart/arcane/adapt/client/ui/UiDraw;"
                    + "Lart/arcane/adapt/client/ui/UiCamera;Lart/arcane/adapt/client/protocol/ServerFrame$InsightTarget;FD)V"))
    private void auram$drawEntityBars(InsightHud hud, UiDraw draw, UiCamera camera, InsightTarget view,
                                      float partialTick, double scale, Operation<Void> drawTarget) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || !auram$bars.update(minecraft)) return;

        var target = view == null ? null : auram$bars.target(view.entityId());
        var kinds = InsightVisibility.targets();
        boolean showTarget = auram$bars.visible(target, camera, partialTick, draw.width(), draw.height(), kinds);
        if (settings.showMarks()) {
            for (var entity : auram$bars.nearby(camera)) {
                if (showTarget && entity == target
                        || !auram$bars.visible(entity, camera, partialTick, draw.width(), draw.height(), kinds)) continue;
                double maxHealth = entity.getMaxHealth();
                double health = maxHealth > 0D ? entity.getHealth() / maxHealth : 0D;
                drawMark(draw, camera, new Mark(entity.getId(), InsightEntityBars.kind(entity), health), partialTick, scale);
            }
        }
        if (showTarget) drawTarget.call(hud, draw, camera, view, partialTick, scale);
    }

    @WrapOperation(method = "drawTarget", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/insight/InsightHud;crosshairOn(Lart/arcane/adapt/client/ui/UiCamera;"
                    + "Lart/arcane/adapt/client/ui/UiEntityPose;Lart/arcane/adapt/client/ui/UiScreenPoint;"
                    + "Lart/arcane/adapt/client/ui/UiScreenPoint;II)Z"))
    private boolean auram$requireDirectAim(UiCamera camera, UiEntityPose pose, UiScreenPoint head, UiScreenPoint feet,
                                          int width, int height, Operation<Boolean> original,
                                          @Local(argsOnly = true) InsightTarget target,
                                          @Local(argsOnly = true) float partialTick) {
        return auram$bars.aimedAt(auram$bars.target(target.entityId()), camera, partialTick);
    }

    @ModifyConstant(method = {"drawMark", "drawTarget"}, constant = @Constant(doubleValue = 0.25D), require = 2)
    private double auram$raiseBars(double clearance) {
        return InsightEntityBars.HEAD_CLEARANCE;
    }

    @ModifyConstant(method = "drawMark", constant = @Constant(doubleValue = 14D))
    private double auram$centerWiderMarks(double width) {
        return InsightEntityBars.WIDTH;
    }

    @ModifyConstant(method = "drawMark", constant = @Constant(intValue = 14))
    private int auram$widenMarks(int width) {
        return InsightEntityBars.WIDTH;
    }

    @ModifyConstant(method = "drawTarget", constant = @Constant(doubleValue = 28D), require = 2)
    private double auram$widenCollapsedTarget(double width) {
        return InsightEntityBars.WIDTH;
    }

    @ModifyVariable(method = "drawTarget", at = @At("HEAD"), argsOnly = true)
    private InsightTarget auram$limitTargetDetails(InsightTarget view) {
        int rank = InsightVisibility.rank();
        if (rank >= InsightRanks.DETAILS || (rank >= InsightRanks.ARMOR || view.armor() == 0D)
                && view.bond() == InsightBond.NONE && view.tags().isEmpty()
                && view.stats().isEmpty() && view.effects().isEmpty()) return view;
        // Older servers still send the original Insight fields at ranks I and II.
        return new InsightTarget(view.entityId(), view.typeId(), view.name(), view.kind(),
                view.health(), view.maxHealth(), view.absorption(),
                rank >= InsightRanks.ARMOR ? view.armor() : 0D, InsightBond.NONE, "",
                List.of(), List.of(), List.of());
    }
}
