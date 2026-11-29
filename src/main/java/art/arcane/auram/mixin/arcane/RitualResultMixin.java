package art.arcane.auram.mixin.arcane;

import art.arcane.auram.compat.arcane.ArcaneRituals;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.stal111.forbidden_arcanus.common.block.entity.forge.HephaestusForgeBlockEntity;
import com.stal111.forbidden_arcanus.common.block.entity.forge.ritual.RitualManager;
import com.stal111.forbidden_arcanus.common.block.entity.forge.essence.EssencesDefinition;
import com.stal111.forbidden_arcanus.core.registry.FARegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RitualManager.class, remap = false)
abstract class RitualResultMixin {
    @Shadow private ServerLevel level;
    @Shadow private BlockPos pos;
    @Unique private boolean arcane$committing;
    @Unique private CompoundTag arcane$pendingRitual;

    @Unique
    private static CompoundTag arcane$canonicalRitualId(CompoundTag tag) {
        if (!tag.contains("ActiveRitual", Tag.TAG_STRING)) return tag;
        String raw = tag.getString("ActiveRitual");
        // The installed serializer writes ResourceKey.toString(), but its loader expects a resource location.
        String prefix = "ResourceKey[" + FARegistries.RITUAL.location() + " / ";
        if (raw.startsWith(prefix) && raw.endsWith("]")) raw = raw.substring(prefix.length(), raw.length() - 1);
        ResourceLocation id = ResourceLocation.tryParse(raw);
        if (id == null) tag.remove("ActiveRitual");
        else tag.putString("ActiveRitual", id.toString());
        return tag;
    }

    @WrapMethod(method = "load")
    private void arcane$deferRitual(CompoundTag tag, Operation<Void> original) {
        if (level == null && tag.contains("ActiveRitual", Tag.TAG_STRING)) {
            // Chunks hydrate their block entities before a ServerLevel is available to resolve the ritual.
            arcane$pendingRitual = arcane$canonicalRitualId(tag.copy());
            return;
        }
        arcane$pendingRitual = null;
        original.call(tag.contains("ActiveRitual", Tag.TAG_STRING) ? arcane$canonicalRitualId(tag.copy()) : tag);
    }

    @WrapMethod(method = "save")
    private CompoundTag arcane$savePendingRitual(CompoundTag tag, Operation<CompoundTag> original) {
        return arcane$pendingRitual == null ? arcane$canonicalRitualId(original.call(tag)) : tag.merge(arcane$pendingRitual);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void arcane$resumeRitual(EssencesDefinition essences, CallbackInfo ci) {
        if (level != null && arcane$pendingRitual != null) {
            ((RitualManager) (Object) this).load(arcane$pendingRitual);
        }
    }

    @WrapMethod(method = "finishRitual")
    private void arcane$finished(Operation<Void> original) {
        var manager = (RitualManager) (Object) this;
        var ritual = level.registryAccess().registryOrThrow(FARegistries.RITUAL).getKey(manager.getActiveRitual());
        var block = level.getBlockEntity(pos);
        // Applying a tier upgrade clears the main slot and can run the native failure callback inside the commit.
        arcane$committing = true;
        try {
            original.call();
        } finally {
            arcane$committing = false;
        }
        if (block instanceof HephaestusForgeBlockEntity forge) ArcaneRituals.finished(forge, ritual);
    }

    @WrapMethod(method = "failRitual")
    private void arcane$failed(Operation<Void> original) {
        var block = level.getBlockEntity(pos);
        original.call();
        if (!arcane$committing && block instanceof HephaestusForgeBlockEntity forge) ArcaneRituals.failed(forge);
    }
}
