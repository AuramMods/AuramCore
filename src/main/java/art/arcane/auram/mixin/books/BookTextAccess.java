package art.arcane.auram.mixin.books;

import net.minecraft.server.network.FilteredText;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.UnaryOperator;

@Mixin(ServerGamePacketListenerImpl.class)
public interface BookTextAccess {
    @Invoker("filterTextPacket")
    CompletableFuture<List<FilteredText>> auram$filterCarriedBook(List<String> text);

    @Invoker("updateBookPages")
    void auram$writeCarriedBook(List<FilteredText> pages, UnaryOperator<String> transform, ItemStack stack);
}
