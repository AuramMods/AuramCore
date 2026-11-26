package art.arcane.auram.smoke.mixin;

import art.arcane.auram.smoke.JoinPacketSample;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundUpdateRecipesPacket;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Forge serializes and joins split packets outside the regular PacketEncoder/Decoder. */
@Mixin(ClientboundUpdateRecipesPacket.class)
abstract class RecipeSyncProbeMixin {
    @WrapMethod(method = "write")
    private void auram$measureRecipeWrite(FriendlyByteBuf buffer, Operation<Void> original) {
        if (!JoinPacketSample.ENABLED) {
            original.call(buffer);
            return;
        }
        var event = new JoinPacketSample();
        int first = buffer.writerIndex();
        event.begin();
        original.call(buffer);
        event.end();
        event.complete("recipe-write", this, buffer.writerIndex() - first);
    }

    @WrapOperation(method = "<init>(Lnet/minecraft/network/FriendlyByteBuf;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/FriendlyByteBuf;readList(Lnet/minecraft/network/FriendlyByteBuf$Reader;)Ljava/util/List;"))
    private List<Recipe<?>> auram$measureRecipeRead(FriendlyByteBuf buffer, FriendlyByteBuf.Reader<Recipe<?>> reader,
                                                   Operation<List<Recipe<?>>> original) {
        if (!JoinPacketSample.ENABLED) return original.call(buffer, reader);
        var event = new JoinPacketSample();
        int first = buffer.readerIndex();
        event.begin();
        var recipes = original.call(buffer, reader);
        event.end();
        event.complete("recipe-read", this, buffer.readerIndex() - first);
        return recipes;
    }
}
