package art.arcane.auram.mixin.books;

import art.arcane.auram.books.BookNetwork;
import art.arcane.auram.client.menu.BookEditSession;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundEditBookPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(BookEditScreen.class)
public abstract class CarriedBookEditMixin implements BookEditSession {
    @Unique
    private long auram$carriedBookToken;

    @Override
    public void auram$setCarriedBookToken(long token) {
        auram$carriedBookToken = token;
    }

    @Redirect(method = "saveChanges", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"))
    private void auram$sendCarriedEdit(ClientPacketListener connection, Packet<?> packet) {
        if (auram$carriedBookToken != 0 && packet instanceof ServerboundEditBookPacket edit) {
            BookNetwork.save(auram$carriedBookToken, edit);
        } else {
            connection.send(packet);
        }
    }
}
