package art.arcane.auram.mixin.ftbquests;

import art.arcane.auram.join.QuestDefinitionNetwork;
import art.arcane.auram.join.QuestDefinitionWire;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.logging.LogUtils;
import dev.ftb.mods.ftbquests.net.SyncQuestsMessage;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ServerQuestFile.class, remap = false)
abstract class ServerQuestDefinitionsMixin implements QuestDefinitionWire.Revision {
    @Unique private static final byte[] auram$unavailable = new byte[0];
    @Unique private QuestDefinitionWire.Snapshot auram$snapshot;
    @Unique private boolean auram$attempted;

    @Override public byte[] auram$definitionDigest() {
        if (!auram$attempted) {
            auram$attempted = true;
            try {
                auram$snapshot = QuestDefinitionWire.Snapshot.capture((ServerQuestFile) (Object) this);
            } catch (RuntimeException e) {
                LogUtils.getLogger().warn("Could not prepare FTB quest definition digest", e);
            }
        }
        return auram$snapshot == null ? auram$unavailable : auram$snapshot.digest();
    }

    @Override public void auram$invalidateDefinitions() {
        auram$attempted = false;
        auram$snapshot = null;
    }

    @Inject(method = "markDirty", at = @At("HEAD"))
    private void auram$definitionEdited(CallbackInfo ci) {
        auram$invalidateDefinitions();
    }

    @WrapOperation(method = "playerLoggedIn", at = @At(value = "INVOKE", target =
            "Ldev/ftb/mods/ftbquests/net/SyncQuestsMessage;sendTo(Lnet/minecraft/server/level/ServerPlayer;)V"))
    private void auram$sendDefinitions(SyncQuestsMessage message, ServerPlayer player, Operation<Void> send) {
        if (QuestDefinitionNetwork.activate(player.connection.connection, this)) return;
        if (auram$snapshot != null) message = auram$snapshot.fullMessage((ServerQuestFile) (Object) this);
        send.call(message, player);
    }
}
