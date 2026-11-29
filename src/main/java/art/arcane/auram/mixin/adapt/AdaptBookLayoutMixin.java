package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.screen.AdaptScreen;
import art.arcane.adapt.client.theme.BookGeometry;
import art.arcane.adapt.client.theme.PageTheme;
import art.arcane.adapt.client.theme.ThemedBook;
import art.arcane.adapt.client.ui.UiDraw;
import art.arcane.adapt.client.ui.kit.Snackbar;
import art.arcane.adapt.client.ui.kit.UiRect;
import art.arcane.auram.client.adapt.AdaptBookViewport;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = AdaptScreen.class, remap = false)
abstract class AdaptBookLayoutMixin {
    @WrapOperation(method = {"solve", "place"}, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lart/arcane/adapt/client/ui/kit/UiRect;inset(I)Lart/arcane/adapt/client/ui/kit/UiRect;"), require = 2)
    private UiRect auram$useViewport(UiRect screen, int margin, Operation<UiRect> inset) {
        return AdaptBookViewport.showsBook(this)
                ? AdaptBookViewport.bounds(screen.width(), screen.height()) : inset.call(screen, margin);
    }

    @ModifyConstant(method = "solve", constant = {@Constant(intValue = 460), @Constant(intValue = 260)}, require = 2)
    private int auram$liftBookSizeCap(int cap) {
        return AdaptBookViewport.showsBook(this) ? Integer.MAX_VALUE : cap;
    }

    @WrapOperation(method = "solve", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/ui/kit/UiLayout;widest(I)I"))
    private int auram$allowWideBook(int height, Operation<Integer> widest) {
        return AdaptBookViewport.showsBook(this) ? Integer.MAX_VALUE : widest.call(height);
    }

    @WrapOperation(method = "solve", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/ui/kit/UiLayout;snap(I)I"), require = 2)
    private int auram$useEntirePageWidth(int width, Operation<Integer> snap) {
        return AdaptBookViewport.showsBook(this) ? width : snap.call(width);
    }

    @WrapOperation(method = "place", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/ui/kit/UiLayout;center(Lart/arcane/adapt/client/ui/kit/UiRect;II)Lart/arcane/adapt/client/ui/kit/UiRect;"))
    private UiRect auram$fillPlate(UiRect viewport, int width, int height, Operation<UiRect> center) {
        // The solver still reserves room for feedback. The plate extends across that reserved area.
        return AdaptBookViewport.showsBook(this) ? viewport : center.call(viewport, width, height);
    }

    @WrapOperation(method = "place", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/ui/kit/Snackbar;place(Lart/arcane/adapt/client/ui/kit/UiRect;Lart/arcane/adapt/client/ui/UiDraw;)V"))
    private void auram$bringFeedbackInside(Snackbar snackbar, UiRect box, UiDraw metrics, Operation<Void> place) {
        if (AdaptBookViewport.showsBook(this)) {
            int inset = Math.min(24, box.width() / 4);
            box = new UiRect(box.x() + inset, box.y() - box.height() - 8, box.width() - 2 * inset, box.height());
        }
        place.call(snackbar, box, metrics);
    }

    @WrapOperation(method = "themedBook", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/theme/ThemedBook;of(Lart/arcane/adapt/client/theme/BookGeometry;Lart/arcane/adapt/client/theme/PageTheme;)Lart/arcane/adapt/client/theme/ThemedBook;"))
    private ThemedBook auram$buildEdgeDecorations(BookGeometry geometry, PageTheme theme, Operation<ThemedBook> create) {
        return AdaptBookViewport.placeDecorations(geometry, () -> create.call(geometry, theme));
    }
}
