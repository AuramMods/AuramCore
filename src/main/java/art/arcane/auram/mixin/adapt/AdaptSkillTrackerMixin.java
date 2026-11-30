package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.hud.HudOptions;
import art.arcane.adapt.client.hud.HudPaint;
import art.arcane.adapt.client.hud.HudWidget;
import art.arcane.adapt.client.hud.HudXpLine;
import art.arcane.adapt.client.ui.UiDraw;
import art.arcane.auram.client.adapt.AdaptDarkPalette;
import art.arcane.auram.client.adapt.AdaptKnowledgeHud;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "art.arcane.adapt.client.hud.SkillTrackerWidget", remap = false)
abstract class AdaptSkillTrackerMixin {
    @Shadow @Final private static int PAD;
    @Shadow @Final private static int GAP;

    @Shadow private static double presence(HudWidget.Frame frame, HudXpLine line) {
        throw new AssertionError();
    }

    @Unique private static final String auram$paper = "Lart/arcane/adapt/client/hud/HudPaint;paper"
            + "(Lart/arcane/adapt/client/ui/UiDraw;IIIIID)V";

    @Inject(method = "lineWidth", at = @At("RETURN"), cancellable = true)
    private void auram$reserveKnowledgeWidth(UiDraw draw, HudWidget.Frame frame, HudOptions.Skills options,
                                            HudXpLine line, CallbackInfoReturnable<Integer> ci) {
        auram$extendWidth(draw, auram$label(line), ci);
    }

    @Inject(method = "pinnedWidth", at = @At("RETURN"), cancellable = true)
    private void auram$reservePinnedKnowledgeWidth(UiDraw draw, HudWidget.Frame frame, HudOptions.Skills options,
                                                  String skill, CallbackInfoReturnable<Integer> ci) {
        auram$extendWidth(draw, auram$label(auram$pinnedAward(frame, skill)), ci);
    }

    @WrapOperation(method = "drawLine", at = @At(value = "INVOKE", target = auram$paper))
    private void auram$appendKnowledge(UiDraw draw, int x, int y, int width, int height, int color, double opacity,
                                       Operation<Void> original, UiDraw argDraw, HudWidget.Frame frame,
                                       HudOptions.Skills options, HudXpLine line) {
        original.call(draw, x, y, width, height, color, opacity);
        auram$drawLabel(draw, x, y, width, height, opacity, auram$label(line));
    }

    @WrapOperation(method = "drawPinned", at = @At(value = "INVOKE", target = auram$paper))
    private void auram$appendPinnedKnowledge(UiDraw draw, int x, int y, int width, int height, int color, double opacity,
                                             Operation<Void> original, UiDraw argDraw, HudWidget.Frame frame,
                                             HudOptions.Skills options, String skill) {
        original.call(draw, x, y, width, height, color, opacity);
        HudXpLine award = auram$pinnedAward(frame, skill);
        if (award != null) {
            auram$drawLabel(draw, x, y, width, height, opacity * presence(frame, award), auram$label(award));
        }
    }

    @Unique
    private static void auram$extendWidth(UiDraw draw, String label, CallbackInfoReturnable<Integer> ci) {
        if (!label.isEmpty()) ci.setReturnValue(ci.getReturnValueI() + GAP + draw.textWidth(label));
    }

    @Unique
    private static void auram$drawLabel(UiDraw draw, int x, int y, int width, int height, double opacity, String label) {
        if (!label.isEmpty()) {
            HudPaint.ink(draw, label, x + width - PAD - draw.textWidth(label),
                    y + (height - draw.lineHeight()) / 2 + 1, HudPaint.GOLD, opacity);
        }
    }

    @Unique
    private static HudXpLine auram$pinnedAward(HudWidget.Frame frame, String skill) {
        for (HudXpLine line : frame.model().xpLines()) {
            if (line.skillId().equals(skill) && !auram$label(line).isEmpty()) return line;
        }
        return null;
    }

    @Unique
    private static String auram$label(HudXpLine line) {
        return line == null ? "" : ((AdaptKnowledgeHud.Row) (Object) line).auram$knowledgeLabel();
    }

    @WrapOperation(method = "drawLine", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/hud/SkillTrackerWidget;paper(D)I"))
    private int auram$tintXpRow(double highlight, Operation<Integer> original,
                                UiDraw draw, HudWidget.Frame frame, HudOptions.Skills options, HudXpLine line) {
        return auram$skillRow(highlight, frame, line.skillId());
    }

    @WrapOperation(method = "drawPinned", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/hud/SkillTrackerWidget;paper(D)I"))
    private int auram$tintPinnedRow(double highlight, Operation<Integer> original,
                                    UiDraw draw, HudWidget.Frame frame, HudOptions.Skills options, String skillId) {
        return auram$skillRow(highlight, frame, skillId);
    }

    private static int auram$skillRow(double highlight, HudWidget.Frame frame, String skillId) {
        var skill = frame.model().skill(skillId);
        int paper = AdaptDarkPalette.card(skill == null ? 0 : skill.color(), skill != null, highlight);
        return (paper & 0xffffff) | 0xf5000000;
    }
}
