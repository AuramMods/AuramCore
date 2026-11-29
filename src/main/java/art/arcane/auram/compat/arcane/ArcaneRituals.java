package art.arcane.auram.compat.arcane;

import art.arcane.auram.compat.adapt.GameplaySkillXp;
import com.stal111.forbidden_arcanus.common.block.entity.forge.HephaestusForgeBlockEntity;
import com.stal111.forbidden_arcanus.common.block.entity.forge.essence.EssenceType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class ArcaneRituals {
    private static final String RUN = "AuramArcaneRitual";

    private ArcaneRituals() {}

    public static void started(HephaestusForgeBlockEntity forge, Player actor, int aurealBefore) {
        if (!(actor instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        ArcaneProgress.establishOwner(forge, player);
        int paid = Math.max(0, aurealBefore - forge.getEssenceManager().getAureal());
        int rankBenefit = ArcaneAdaptations.benefit(player, ArcaneAdaptations.Perk.RITUAL);
        var ticket = new CompoundTag();
        ticket.putUUID("Player", player.getUUID());
        ticket.putInt("Rebate", (int) (paid * (long) rankBenefit / 100));
        forge.getPersistentData().put(RUN, ticket);
        forge.setChanged();
    }

    public static void finished(HephaestusForgeBlockEntity forge, ResourceLocation ritual) {
        var ticket = take(forge);
        if (ritual == null || !ticket.hasUUID("Player") || !(forge.getLevel() instanceof ServerLevel level)) return;
        int rebate = ticket.getInt("Rebate");
        if (rebate > 0) forge.getEssenceManager().increaseEssence(EssenceType.AUREAL, rebate);
        var player = ArcaneProgress.operator(level, ticket.getUUID("Player"));
        ArcaneProgress.work(player, "ritual/work", 13, "ritual_beginner", 0, 0);
        ArcaneProgress.work(player, "ritual/" + ritual, 16, "ritual", 2, 22);
    }

    public static void failed(HephaestusForgeBlockEntity forge) {
        take(forge);
    }

    private static CompoundTag take(HephaestusForgeBlockEntity forge) {
        var data = forge.getPersistentData();
        var ticket = data.getCompound(RUN);
        if (data.contains(RUN)) {
            data.remove(RUN);
            forge.setChanged();
        }
        return ticket;
    }
}
