package art.arcane.auram.mixin.join;

import art.arcane.auram.join.JoinSnapshotNetwork;
import art.arcane.auram.join.QuestDefinitionNetwork;
import net.minecraft.network.Connection;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.network.HandshakeHandler;
import net.minecraftforge.network.NetworkRegistry;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(value = HandshakeHandler.class, remap = false)
abstract class JoinHandshakeMixin {
    @Shadow @Final private Connection manager;
    @Shadow private List<NetworkRegistry.LoginPayload> messageList;
    @Unique private boolean auram$snapshotOffered;
    @Unique private boolean auram$questsOffered;

    @Inject(method = "tickServer", at = @At("HEAD"))
    private void auram$offerAfterModList(CallbackInfoReturnable<Boolean> callback) {
        if (!auram$questsOffered && ModList.get().isLoaded("ftbquests")) {
            var quests = QuestDefinitionNetwork.offer(manager);
            if (quests != null) {
                messageList.add(quests);
                auram$questsOffered = true;
            }
        }
        if (auram$snapshotOffered) return;
        // A modded client only advertises this optional channel after Forge's mod-list reply.
        // Append after the existing registry and configuration payloads.
        var offer = JoinSnapshotNetwork.offer(manager);
        if (offer != null) {
            messageList.add(offer);
            auram$snapshotOffered = true;
        }
    }
}
