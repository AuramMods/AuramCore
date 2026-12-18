package art.arcane.auram.origin;

import art.arcane.adapt.platform.value.Id;
import art.arcane.auram.Auram;
import art.arcane.auram.books.JournalGuides;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class GuidePolicy {
    private GuidePolicy() {}

    public static void install() {
        JournalGuides.install(Auram.class.getResourceAsStream("/auram/journal-guides.json"),
                OriginReset::pending, GuidePolicy::hasXp);
    }

    private static boolean hasXp(ServerPlayer player, ResourceLocation skill) {
        if (!AuramSkills.isAssigned(player, skill)) return false;
        var profile = AuramAdapt.profile(player);
        if (profile == null) return false;
        var progress = profile.skill(Id.parse(skill.toString()));
        return qualifies(progress.isAvailable(), progress.xp());
    }

    static boolean qualifies(boolean available, double storedXp) {
        return available && storedXp >= 1;
    }
}
