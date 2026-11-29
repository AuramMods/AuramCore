package art.arcane.auram.mixin.arsmagicalegacy.progression;

import art.arcane.auram.compat.ars.ArsProgress;
import com.github.minecraftschurlimods.arsmagicalegacy.api.spell.ISpell;
import com.github.minecraftschurlimods.arsmagicalegacy.api.spell.ISpellComponent;
import com.github.minecraftschurlimods.arsmagicalegacy.api.spell.ISpellModifier;
import com.github.minecraftschurlimods.arsmagicalegacy.api.spell.SpellCastResult;
import com.github.minecraftschurlimods.arsmagicalegacy.common.spell.SpellHelper;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(value = SpellHelper.class, remap = false)
public class ArsEffectMixin {
    @WrapOperation(method = "invoke", at = @At(value = "INVOKE", target = "Lcom/github/minecraftschurlimods/arsmagicalegacy/api/spell/ISpellComponent;invoke(Lcom/github/minecraftschurlimods/arsmagicalegacy/api/spell/ISpell;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/Level;Ljava/util/List;Lnet/minecraft/world/phys/EntityHitResult;II)Lcom/github/minecraftschurlimods/arsmagicalegacy/api/spell/SpellCastResult;"))
    private SpellCastResult auram$entityEffect(ISpellComponent component, ISpell spell, LivingEntity caster, Entity direct,
                                               Level level, List<ISpellModifier> modifiers, EntityHitResult hit, int index,
                                               int castingTicks, Operation<SpellCastResult> original,
                                               @Local(argsOnly = true) boolean awardXp) {
        if (!(caster instanceof ServerPlayer player) || !awardXp) {
            return original.call(component, spell, caster, direct, level, modifiers, hit, index, castingTicks);
        }
        var part = component.getId();
        var living = hit.getEntity() instanceof LivingEntity entity ? entity : null;
        boolean heal = part.equals(ArsProgress.id("heal"));
        float health = heal && living != null ? living.getHealth() : 0F;
        var result = original.call(component, spell, caster, direct, level, modifiers, hit, index, castingTicks);
        if (result.isSuccess() && (!heal || living != null && living.getHealth() > health)) {
            ArsProgress.effect(player, part, direct);
        }
        return result;
    }

    @WrapOperation(method = "invoke", at = @At(value = "INVOKE", target = "Lcom/github/minecraftschurlimods/arsmagicalegacy/api/spell/ISpellComponent;invoke(Lcom/github/minecraftschurlimods/arsmagicalegacy/api/spell/ISpell;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/level/Level;Ljava/util/List;Lnet/minecraft/world/phys/BlockHitResult;II)Lcom/github/minecraftschurlimods/arsmagicalegacy/api/spell/SpellCastResult;"))
    private SpellCastResult auram$blockEffect(ISpellComponent component, ISpell spell, LivingEntity caster, Entity direct,
                                              Level level, List<ISpellModifier> modifiers, BlockHitResult hit, int index,
                                              int castingTicks, Operation<SpellCastResult> original,
                                              @Local(argsOnly = true) boolean awardXp) {
        var result = original.call(component, spell, caster, direct, level, modifiers, hit, index, castingTicks);
        if (result.isSuccess() && caster instanceof ServerPlayer player && awardXp) {
            ArsProgress.effect(player, component.getId(), direct);
        }
        return result;
    }
}
