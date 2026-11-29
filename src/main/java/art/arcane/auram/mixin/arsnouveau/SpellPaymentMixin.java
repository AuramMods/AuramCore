package art.arcane.auram.mixin.arsnouveau;

import art.arcane.auram.compat.arsnouveau.NouveauProgress;
import com.hollingsworth.arsnouveau.api.spell.SpellResolver;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = SpellResolver.class, remap = false)
abstract class SpellPaymentMixin {
    @WrapMethod(method = "expendMana")
    private void auram$paidCast(Operation<Void> original) {
        var player = NouveauProgress.bookCaster(((SpellResolver) (Object) this).spellContext);
        var mana = player == null ? null : CapabilityRegistry.getMana(player).orElse(null);
        double before = mana == null ? 0 : mana.getCurrentMana();
        original.call();
        if (mana != null) NouveauProgress.spentMana(player, before - mana.getCurrentMana());
    }
}
