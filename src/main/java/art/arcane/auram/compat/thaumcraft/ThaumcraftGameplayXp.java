package art.arcane.auram.compat.thaumcraft;

import art.arcane.auram.compat.adapt.GameplaySkillXp;
import com.leclowndu93150.thaumaturge.api.crucible.CrucibleEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;

public final class ThaumcraftGameplayXp {
    private static final ThreadLocal<Scan> ACTIVE_SCAN = new ThreadLocal<>();

    private ThaumcraftGameplayXp() {}

    static void install() {
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(ThaumcraftGameplayXp::crucible);
        bus.addListener(EventPriority.LOWEST, ThaumcraftGameplayXp::onKill);
    }

    /** The normal Thaumometer entry point can also scan the contents of its target. */
    public static void scan(Player actor, Runnable original) {
        if (!(actor instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) {
            original.run();
            return;
        }
        Scan previous = ACTIVE_SCAN.get();
        var current = new Scan(player);
        ACTIVE_SCAN.set(current);
        try {
            original.run();
        } finally {
            if (previous == null) ACTIVE_SCAN.remove();
            else ACTIVE_SCAN.set(previous);
        }
        if (current.points > 0) {
            ThaumcraftProgress.enroll(player);
            GameplaySkillXp.award(player, ThaumcraftProgress.SKILL, "scan", 3 * current.points);
        }
    }

    public static void aspectGranted(ServerPlayer player, int points) {
        Scan scan = ACTIVE_SCAN.get();
        if (scan != null && scan.player == player && points > 0) scan.points += points;
    }

    public static void arcaneCraft(ServerPlayer player, ItemStack output) {
        if (!output.isEmpty()) repeat(player, "arcane_workbench", 14, 240);
    }

    static void infusion(ServerPlayer player) {
        repeat(player, "infusion", 40, 240);
    }

    private static void crucible(CrucibleEvent.Crafted event) {
        if (event.getPlayer() instanceof ServerPlayer player && !event.getOutput().isEmpty()) {
            repeat(player, "alchemy", 8 + Math.min(12, event.getConsumed().totalAmount() / 4), 240);
        }
    }

    public static void thaumatorium(ServerPlayer player, ItemStack output) {
        if (!output.isEmpty()) repeat(player, "alchemy", 12, 240);
    }

    public static void crystalMined(ServerPlayer player) {
        repeat(player, "crystals", 5, 60);
    }

    private static void onKill(LivingDeathEvent event) {
        var entity = event.getEntity();
        if (event.getSource().getEntity() instanceof ServerPlayer player
                && entity.getType().getCategory() == MobCategory.MONSTER
                && "thaumaturge".equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace())) {
            int amount = entity.getMaxHealth() >= 100 ? 32 : entity.getMaxHealth() >= 40 ? 16 : 8;
            repeat(player, "combat", amount, 120);
        }
    }

    private static void repeat(ServerPlayer player, String activity, int amount, int limit) {
        if (!GameplaySkillXp.eligible(player)) return;
        ThaumcraftProgress.enroll(player);
        GameplaySkillXp.repeated(player, ThaumcraftProgress.SKILL, activity, amount, limit);
    }

    private static final class Scan {
        private final ServerPlayer player;
        private long points;

        private Scan(ServerPlayer player) {
            this.player = player;
        }
    }
}
