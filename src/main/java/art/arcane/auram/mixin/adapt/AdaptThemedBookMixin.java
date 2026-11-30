package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.theme.BookGeometry;
import art.arcane.adapt.client.theme.Dressing;
import art.arcane.adapt.client.theme.ThemeKit;
import art.arcane.adapt.client.theme.ThemeSprite;
import art.arcane.adapt.client.theme.ThemedBook;
import art.arcane.adapt.client.ui.UiDraw;
import art.arcane.auram.client.adapt.AdaptDarkPalette;
import art.arcane.auram.client.adapt.AdaptBookViewport;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ThemedBook.class, remap = false)
abstract class AdaptThemedBookMixin {
    @Shadow @Final private BookGeometry g;

    @WrapOperation(method = "emitters", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/theme/Dressing$Emitter;x()I"))
    private int auram$bringEdgeParticlesInsideX(Dressing.Emitter emitter, Operation<Integer> origin) {
        int x = origin.call(emitter);
        return AdaptBookViewport.isFullBleed(g) ? auram$keepInside(x, g.book().x0(), g.book().x1()) : x;
    }

    @WrapOperation(method = "emitters", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/theme/Dressing$Emitter;y()I"))
    private int auram$bringEdgeParticlesInsideY(Dressing.Emitter emitter, Operation<Integer> origin) {
        int y = origin.call(emitter);
        return AdaptBookViewport.isFullBleed(g) ? auram$keepInside(y, g.book().y0(), g.book().y1()) : y;
    }

    @WrapOperation(method = "flyers", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/theme/ThemedBook;blit(Lart/arcane/adapt/client/ui/UiDraw;Lart/arcane/adapt/client/theme/ThemeKit;Lart/arcane/adapt/client/theme/ThemeSprite;IID)V"))
    private void auram$showFlyersAlongHeader(UiDraw draw, ThemeKit kit, ThemeSprite sprite, int x, int y,
                                            double alpha, Operation<Void> blit) {
        blit.call(draw, kit, sprite, x, AdaptBookViewport.isFullBleed(g) ? y + 22 : y, alpha);
    }

    @WrapOperation(method = "wisp", at = @At(value = "INVOKE", target = "Lart/arcane/adapt/client/theme/BookGeometry$Box;y0()I"))
    private int auram$bringTopWispsInside(BookGeometry.Box cover, Operation<Integer> edge) {
        return edge.call(cover) + (AdaptBookViewport.isFullBleed(g) ? 22 : 0);
    }

    @WrapOperation(method = "wisp", at = @At(value = "INVOKE", target = "Lart/arcane/adapt/client/theme/BookGeometry$Box;y1()I"))
    private int auram$bringBottomWispsInside(BookGeometry.Box cover, Operation<Integer> edge) {
        return edge.call(cover) - (AdaptBookViewport.isFullBleed(g) ? 22 : 0);
    }

    @Unique
    private static int auram$keepInside(int origin, int first, int last) {
        int margin = Math.min(12, (last - first) / 2);
        return Math.max(first + margin, Math.min(last - margin, origin));
    }

    @ModifyExpressionValue(method = "sheet", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/theme/ThemedBook;paper()I"))
    private int auram$tintPaper(int paper, @Local(argsOnly = true, ordinal = 0) int left,
                               @Local(argsOnly = true, ordinal = 2) int right) {
        return AdaptDarkPalette.page(((ThemedBook) (Object) this).owner((left + right) / 2).color('p'));
    }
}
