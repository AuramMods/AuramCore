package art.arcane.auram.mixin.chat;

import art.arcane.auram.client.chat.CompactChatMessage;
import art.arcane.auram.client.chat.FtbChatColor;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.GuiMessageTag;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChatListener.class)
public abstract class ChatListenerMixin {
    @Shadow @Final private Minecraft minecraft;

    @WrapOperation(method = "showMessageToPlayer", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/gui/components/ChatComponent;addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V"), require = 2)
    private void auram$decoratePlayer(ChatComponent chat, Component message, MessageSignature signature,
                                      GuiMessageTag tag, Operation<Void> add, @Local(argsOnly = true) GameProfile sender) {
        var connection = minecraft.getConnection();
        var info = connection == null ? null : connection.getPlayerInfo(sender.getId());
        add.call(chat, CompactChatMessage.player(message, sender, info), signature, tag);
    }

    @WrapOperation(method = "handleSystemMessage", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/gui/components/ChatComponent;addMessage(Lnet/minecraft/network/chat/Component;)V"))
    private void auram$decorateFtbTeam(ChatComponent chat, Component message, Operation<Void> add) {
        var connection = minecraft.getConnection();
        if (connection != null && ModList.get().isLoaded("ftbteams")) {
            message = CompactChatMessage.ftbTeam(message, connection::getPlayerInfo, FtbChatColor::teamName);
        }
        add.call(chat, message);
    }
}
