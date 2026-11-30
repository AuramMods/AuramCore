package art.arcane.auram.mixin.witchery;

import art.arcane.auram.client.menu.BookLibraryClient;
import art.arcane.witchery.client.GuideBookScreen;
import art.arcane.witchery.item.GuideBookItem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GuideBookScreen.class, remap = false)
abstract class ArchivedGuideScreenMixin {
    @Invoker("<init>")
    static GuideBookScreen auram$create(int slot, GuideBookItem.Volume volume, ItemStack book, Level level, int knownSpells) {
        throw new AssertionError();
    }

    @Inject(method = "open", at = @At("HEAD"), cancellable = true)
    private static void auram$openArchivedGuide(int slot, GuideBookItem.Volume volume, int knownSpells, CallbackInfo ci) {
        ItemStack book = BookLibraryClient.waitingNativeBook();
        if (book.isEmpty() || GuideBookItem.volume(book) != volume) return;
        var client = Minecraft.getInstance();
        if (client.level == null) return;
        // A virtual guide has no inventory slot for Witchery to update on close.
        client.setScreen(auram$create(-1, volume, book, client.level, knownSpells));
        ci.cancel();
    }
}
