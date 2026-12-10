package art.arcane.auram.phantom;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

public final class PhantomRetaliationGoal extends TargetGoal {
    private int handledHit = -1;

    public PhantomRetaliationGoal(Phantom phantom) {
        super(phantom, true);
        setFlags(EnumSet.of(Goal.Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        return mob.getLastHurtByMobTimestamp() != handledHit
                && mob.getLastHurtByMob() instanceof Player attacker
                && canAttack(attacker, TargetingConditions.forCombat().ignoreLineOfSight());
    }

    @Override
    public void start() {
        handledHit = mob.getLastHurtByMobTimestamp();
        mob.setTarget(mob.getLastHurtByMob());
        targetMob = mob.getTarget();
        if (targetMob instanceof Player) {
            mob.playSound(SoundEvents.PHANTOM_AMBIENT, 1.0F, mob.getVoicePitch());
        }
        super.start();
    }

    @Override
    protected double getFollowDistance() {
        // Vanilla phantoms climb 20–39 blocks above their target before swooping.
        return 64.0;
    }
}
