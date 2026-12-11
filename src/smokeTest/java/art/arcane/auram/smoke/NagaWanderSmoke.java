package art.arcane.auram.smoke;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

public final class NagaWanderSmoke {
    public static boolean active;
    public static int searches;
    public static Vec3 destination;

    static void run(MinecraftServer server) throws Exception {
        var level = server.overworld();
        var clock = server.getWorldData().overworldData();
        long start = level.getGameTime();
        var type = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("mowziesmobs", "naga"));
        Mob naga = (Mob) type.create(level);
        naga.moveTo(4.5, 16, 4.5);
        var ctor = Class.forName(naga.getClass().getName() + "$WanderGoal").getDeclaredConstructor(naga.getClass());
        ctor.setAccessible(true);
        Goal wander = (Goal) ctor.newInstance(naga);
        active = true;
        try {
            for (int tick = 0; tick < 120; tick++) {
                clock.setGameTime(start + tick);
                if (wander.canUse()) wander.start();
            }
            check(searches >= 8 && searches <= 15, "blocked starts: " + searches);
            searches = 0;
            for (int tick = 120; tick < 240; tick++) {
                clock.setGameTime(start + tick);
                wander.tick();
            }
            check(searches >= 16 && searches <= 30, "ground reacquisition attempts: " + searches);
            destination = naga.position().add(12, 0, 0);
            for (int tick = 240; tick < 248; tick++) {
                clock.setGameTime(start + tick);
                wander.tick();
            }
            check(!naga.getNavigation().isDone() && wander.canContinueToUse(), "open route after a failed search");
            var target = EntityType.ZOMBIE.create(level);
            naga.setTarget(target);
            check(!wander.canContinueToUse(), "wander releases movement on target acquisition");
            wander.stop();
            check(!wander.canUse() && naga.getNavigation().isDone(), "combat owns movement");
            naga.setTarget(null);
            check(wander.canUse(), "wander available after combat");
        } finally {
            active = false;
            destination = null;
            searches = 0;
            clock.setGameTime(start);
        }
    }

    private static void check(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }
}
