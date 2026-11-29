package art.arcane.auram.mixin.chat;

import art.arcane.auram.client.chat.CompactChatLine;
import art.arcane.auram.client.chat.CompactChatMessage;
import dzwdz.chat_heads.ChatHeads;
import dzwdz.chat_heads.HeadData;
import net.minecraft.client.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ChatHeads.class, remap = false)
public abstract class ChatHeadsMixin {
    @Inject(method = "getLineData", at = @At("HEAD"), cancellable = true)
    private static void auram$skipSecondHead(CallbackInfoReturnable<HeadData> callback) {
        if (CompactChatMessage.isWrapping()) callback.setReturnValue(HeadData.EMPTY);
    }

    @Inject(method = "getChatOffset(Ldzwdz/chat_heads/HeadData;)I", at = @At("HEAD"), cancellable = true)
    private static void auram$keepWrapWidth(HeadData data, CallbackInfoReturnable<Integer> callback) {
        if (CompactChatMessage.isWrapping()) callback.setReturnValue(0);
    }

    @Inject(method = "getChatOffset(Lnet/minecraft/client/GuiMessage$Line;)I", at = @At("HEAD"), cancellable = true)
    private static void auram$keepLinePosition(GuiMessage.Line line, CallbackInfoReturnable<Integer> callback) {
        if (line.content() instanceof CompactChatLine) callback.setReturnValue(0);
    }
}
