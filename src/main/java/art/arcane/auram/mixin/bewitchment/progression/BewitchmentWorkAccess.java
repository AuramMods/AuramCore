package art.arcane.auram.mixin.bewitchment.progression;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "moriyashiine.bewitchment.api.BewitchmentAPI", remap = false)
public interface BewitchmentWorkAccess {
    @Invoker("getFamiliar")
    static EntityType<?> auram$familiar(Player player) {
        throw new AssertionError();
    }

    @Invoker("isPledged")
    static boolean auram$pledged(Player player, String pledge) {
        throw new AssertionError();
    }

    @Invoker("isVampire")
    static boolean auram$vampire(Entity player, boolean allForms) {
        throw new AssertionError();
    }

    @Invoker("isWerewolf")
    static boolean auram$werewolf(Entity player, boolean allForms) {
        throw new AssertionError();
    }
}
