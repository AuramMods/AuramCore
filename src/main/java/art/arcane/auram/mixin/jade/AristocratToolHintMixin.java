package art.arcane.auram.mixin.jade;

import art.arcane.auram.origin.AristocratTools;
import art.arcane.auram.origin.OriginNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import snownee.jade.addon.harvest.HarvestToolProvider;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IJadeProvider;
import snownee.jade.api.ITooltip;

import java.util.function.Function;

@Pseudo
@Mixin(targets = "snownee.jade.impl.BlockAccessorClientHandler", remap = false)
abstract class AristocratToolHintMixin {
    @Inject(method = "gatherComponents(Lsnownee/jade/api/BlockAccessor;Ljava/util/function/Function;)V", at = @At("TAIL"))
    private void auram$showRequiredTools(BlockAccessor accessor, Function<IJadeProvider, ITooltip> tooltips, CallbackInfo callback) {
        if (!OriginNetwork.aristocratToolHints() || accessor.isFakeBlock()) return;
        var state = accessor.getBlockState();
        if (state.getDestroySpeed(accessor.getLevel(), accessor.getPosition()) < 0) return;
        var tools = AristocratTools.matching(state);
        if (tools.isEmpty() && !state.requiresCorrectToolForDrops()) return;
        var player = accessor.getPlayer();
        var names = tools.isEmpty() ? Component.translatable("auram.aristocrat.tool.harvest_tier")
                : ComponentUtils.formatList(tools, Component.literal(" / "), tool -> Component.translatable(tool.translationKey()));
        boolean correct = player != null && AristocratTools.canBreak(player.getMainHandItem(), state, tools);
        tooltips.apply(HarvestToolProvider.INSTANCE)
                .add(Component.translatable("auram.aristocrat.tool.hint", names)
                        .withStyle(correct ? ChatFormatting.GREEN : ChatFormatting.GOLD), AristocratTools.JADE_HINT);
    }
}
