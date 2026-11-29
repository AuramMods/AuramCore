package art.arcane.auram.compat.thaumcraft;

import com.leclowndu93150.thaumaturge.api.golems.seals.SealPos;
import com.leclowndu93150.thaumaturge.api.golems.tasks.Task;
import com.leclowndu93150.thaumaturge.content.golem.EntityThaumaturgeGolem;
import com.leclowndu93150.thaumaturge.content.golem.seals.SealAccess;
import com.leclowndu93150.thaumaturge.content.golem.seals.SealHandler;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.WeakHashMap;

public final class GolemForeman {
    private static final Map<EntityThaumaturgeGolem, BlockedStep> BLOCKED = new WeakHashMap<>();
    private static final long STEP_MEMORY_TICKS = 200;

    private GolemForeman() {}

    public static void blocked(EntityThaumaturgeGolem golem, Task task, boolean path) {
        if (golem.level().isClientSide() || task.isEnded()) return;
        var now = golem.level().getGameTime();
        var prior = BLOCKED.get(golem);
        if (prior != null && prior.task == task.id() && prior.path != path && prior.expires > now) return;
        BLOCKED.put(golem, new BlockedStep(task.id(), task.origin(), task.pos().immutable(), path, now + STEP_MEMORY_TICKS));
    }

    public static void blockedCandidate(EntityThaumaturgeGolem golem, Task task) {
        var prior = BLOCKED.get(golem);
        if (prior == null || prior.task == task.id() || prior.expires <= golem.level().getGameTime()) {
            blocked(golem, task, true);
        }
    }

    public static void arrived(EntityThaumaturgeGolem golem, Task task) {
        var prior = BLOCKED.get(golem);
        if (prior != null && prior.task == task.id() && prior.path) BLOCKED.remove(golem);
    }

    public static void completed(EntityThaumaturgeGolem golem) {
        BLOCKED.remove(golem);
    }

    static Component inspect(ServerPlayer player, int rank) {
        if (!player.getMainHandItem().is(TTItems.GOLEM_BELL.get()) && !player.getOffhandItem().is(TTItems.GOLEM_BELL.get())) return null;
        if (!(ThaumcraftTargeting.lookedAtEntity(player, 4 + rank * 4) instanceof EntityThaumaturgeGolem golem)
                || golem.ownerIdentity().filter(player.getUUID()::equals).isEmpty()) return null;
        var blocked = BLOCKED.get(golem);
        if (blocked == null || blocked.expires <= golem.level().getGameTime()) return null;
        Task current = golem.getTask();
        if (current != null && current.id() != blocked.task) return null;
        if (blocked.origin != null) {
            if (!player.serverLevel().hasChunkAt(blocked.origin.pos())) return null;
            var seal = SealHandler.getSealEntity(player.level(), blocked.origin);
            if (seal == null || !SealAccess.mayEdit(player, seal)) return null;
        }
        if (!player.serverLevel().hasChunkAt(blocked.target)) return null;
        String key = blocked.path ? "auram.thaumcraft.foreman.path" : "auram.thaumcraft.foreman.work";
        return Component.translatable(key, blocked.target.getX(), blocked.target.getY(), blocked.target.getZ());
    }

    private record BlockedStep(int task, SealPos origin, BlockPos target, boolean path, long expires) {}
}
