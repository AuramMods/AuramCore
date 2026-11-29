package art.arcane.auram.mixin.trinkster;

import com.mcjty.fancytrinkets.modules.effects.imp.DamageReductionEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = DamageReductionEffect.class, remap = false)
public interface NativeWardAccess {
    @Accessor("dmgId") String auram$damageKind();
    @Accessor("factor") float auram$damageFactor();
}
