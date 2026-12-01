package art.arcane.auram.smoke.mixin;

import art.arcane.auram.smoke.JoinPacketSample;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraftforge.network.filters.VanillaPacketSplitter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = VanillaPacketSplitter.class, remap = false)
abstract class ForgeSplitPacketDecodeProbeMixin {
    @WrapOperation(method = "onClientPacket", at = @At(value = "INVOKE", remap = true, target =
            "Lnet/minecraft/network/ConnectionProtocol;createPacket(Lnet/minecraft/network/protocol/PacketFlow;"
                    + "ILnet/minecraft/network/FriendlyByteBuf;)Lnet/minecraft/network/protocol/Packet;"))
    private static Packet<?> auram$measureReassembledPacket(ConnectionProtocol protocol, PacketFlow flow, int id,
                                                            FriendlyByteBuf input, Operation<Packet<?>> decode) {
        if (!JoinPacketSample.ENABLED) return decode.call(protocol, flow, id, input);
        var event = new JoinPacketSample();
        int start = input.readerIndex();
        event.begin();
        Packet<?> packet = decode.call(protocol, flow, id, input);
        event.end();
        if (packet != null) event.complete("decode", packet, input.readerIndex() - start);
        return packet;
    }
}
