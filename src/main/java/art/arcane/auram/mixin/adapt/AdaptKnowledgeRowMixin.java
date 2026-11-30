package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.hud.HudXpLine;
import art.arcane.auram.client.adapt.AdaptKnowledgeHud;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = HudXpLine.class, remap = false)
abstract class AdaptKnowledgeRowMixin implements AdaptKnowledgeHud.Row {
    @Shadow int level;
    @Shadow double progress;
    @Shadow long updatedAt;
    @Shadow String levelText;
    @Shadow abstract void reset(String skill, long now);

    @Unique private long auram$knowledge;
    @Unique private String auram$knowledgeLabel = "";

    @Inject(method = "reset", at = @At("RETURN"))
    private void auram$clearKnowledge(String skill, long now, CallbackInfo ci) {
        auram$knowledge = 0;
        auram$knowledgeLabel = "";
    }

    @Override
    public void auram$startKnowledgeRow(String skill, int level, double progress, long now) {
        reset(skill, now);
        this.level = level;
        levelText = Integer.toString(level);
        this.progress = Math.max(0D, Math.min(1D, progress));
    }

    @Override
    public void auram$addKnowledge(long amount, long now) {
        auram$knowledge += Math.min(amount, Long.MAX_VALUE - auram$knowledge);
        auram$knowledgeLabel = Component.translatable("auram.hud.knowledge_gain", auram$knowledge).getString();
        updatedAt = now;
    }

    @Override
    public String auram$knowledgeLabel() {
        return auram$knowledgeLabel;
    }
}
