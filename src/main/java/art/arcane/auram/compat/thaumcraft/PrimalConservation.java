package art.arcane.auram.compat.thaumcraft;

import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPart;
import com.leclowndu93150.thaumaturge.api.wands.WandAccess;
import com.leclowndu93150.thaumaturge.api.wands.WandVis;
import com.leclowndu93150.thaumaturge.content.wands.ItemWand;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTSpellBehaviors;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Set;

public final class PrimalConservation {
    private static final Set<String> UTILITY_EFFECTS = Set.of("break", "exchange", "harvest", "ward", "blink");
    private static final Set<String> UTILITY_DELIVERY = Set.of("origin", "touch", "bolt", "projectile", "self", "architect");
    private static final Set<String> UTILITY_MODIFIERS = Set.of("stat", "scatter", "fan", "echo");
    private static final int[] REFUND_PERCENT = {0, 5, 8, 12};
    private static final int[] PER_ASPECT_CAP = {0, 20, 30, 40};
    private static final String COOLDOWN = "conservation_next";

    private PrimalConservation() {}

    public static int eligibleRank(ServerPlayer player, ItemStack wand, Spell spell) {
        if (player.getAbilities().instabuild || !(wand.getItem() instanceof ItemWand)
                || ThaumcraftAdaptations.playerData(player).getLong(COOLDOWN) > now(player)) return 0;
        int rank = ThaumcraftAdaptations.rank(player, ThaumcraftAdaptations.Ability.CONSERVATION);
        return rank > 0 && isUtility(player, spell) ? rank : 0;
    }

    private static boolean isUtility(ServerPlayer player, Spell spell) {
        var parts = player.level().registryAccess().registryOrThrow(SpellPart.REGISTRY_KEY);
        boolean utilityEffect = false;
        for (var node : spell.nodes()) {
            var part = parts.get(node.part());
            if (part == null) return false;
            ResourceLocation behavior = TTSpellBehaviors.registry().getKey(part.behavior().type());
            if (behavior == null || !"thaumaturge".equals(behavior.getNamespace())) return false;
            String path = behavior.getPath();
            switch (part.kind()) {
                case EFFECT -> {
                    if (!UTILITY_EFFECTS.contains(path)) return false;
                    utilityEffect = true;
                }
                case DELIVERY -> {
                    if (!UTILITY_DELIVERY.contains(path)) return false;
                }
                case MODIFIER -> {
                    if (!UTILITY_MODIFIERS.contains(path)) return false;
                }
                default -> {
                    if (!"origin".equals(path)) return false;
                }
            }
        }
        return utilityEffect;
    }

    public static void refund(ServerPlayer player, ItemStack wand, WandVis before, int rank) {
        var after = WandAccess.getAllVis(wand);
        boolean refunded = false;
        for (var entry : before.centivis().entrySet()) {
            var aspect = entry.getKey();
            int spent = entry.getValue() - after.amount(aspect);
            if (spent <= 0) continue;
            int grant = (int) Math.min(PER_ASPECT_CAP[rank], (long) spent * REFUND_PERCENT[rank] / 100);
            if (grant > 0 && WandVisHelper.addRealVis(wand, aspect, grant, true) < grant) refunded = true;
        }
        if (refunded) {
            var state = ThaumcraftAdaptations.playerData(player);
            state.putLong(COOLDOWN, now(player) + 20L * (12 - rank * 2));
            ThaumcraftAdaptations.save(player, state);
        }
    }

    private static long now(ServerPlayer player) {
        return player.server.overworld().getGameTime();
    }
}
