package art.arcane.auram.mixin.botania;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import vazkii.botania.common.entity.GaiaGuardianEntity;

import java.util.List;
import java.util.UUID;

@Mixin(value = GaiaGuardianEntity.class, remap = false)
public interface GaiaParticipantsXpMixin {
    @Accessor("playersWhoAttacked")
    List<UUID> auram$participants();
}
