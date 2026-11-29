package art.arcane.auram.compat.astral;

import art.arcane.auram.compat.adapt.GameplaySkillXp;
import hellfirepvp.astralsorcery.common.constellation.BaseConstellation;
import hellfirepvp.astralsorcery.common.event.ResearchEvent;
import hellfirepvp.astralsorcery.common.lib.BlocksAS;
import hellfirepvp.astralsorcery.common.lib.RegistriesAS;
import hellfirepvp.astralsorcery.common.recipe.altar.AltarRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;

public final class AstralGameplayXp {
    private AstralGameplayXp() {}

    static void install() {
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(AstralGameplayXp::onTableCraft);
        bus.addListener(AstralGameplayXp::onCharted);
        bus.addListener(AstralGameplayXp::onFocalPoint);
        bus.addListener(AstralGameplayXp::onLumen);
        bus.addListener(AstralGameplayXp::onPlayerAttuned);
    }

    private static void onTableCraft(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !event.getCrafting().isEmpty()
                && AstralProgress.ASTRA.equals(BuiltInRegistries.ITEM.getKey(event.getCrafting().getItem()).getNamespace())) {
            repeat(player, "workbench", 6, 100);
        }
    }

    static void mined(ServerPlayer player, BlockState state) {
        if (state.is(BlocksAS.AQUAMARINE_SHALE.get())) repeat(player, "mining", 4, 64);
        else if (state.is(BlocksAS.ROCK_CRYSTAL_ORE.get())) repeat(player, "mining", 9, 64);
        else if (state.is(BlocksAS.STARMETAL_ORE.get())) repeat(player, "mining", 7, 64);
    }

    static void altar(ServerPlayer player, AltarRecipe recipe) {
        int xp = switch (recipe.getRequiredType()) {
            case ILLUMINATION -> 15;
            case RESONANCE -> 22;
            case LUMINANCE -> 32;
            case RADIANCE -> 44;
        };
        repeat(player, "starlight_altar", xp, 260);
    }

    static void infusion(ServerPlayer player) {
        repeat(player, "starlight_infusion", 26, 240);
    }

    public static void focalCraft(ServerPlayer player) {
        repeat(player, "focal_point_craft", 16, 160);
    }

    public static void liquidCraft(ServerPlayer player) {
        repeat(player, "liquid_starlight", 10, 120);
    }

    public static void itemAttuned(ServerPlayer player, ItemStack item) {
        if (!item.isEmpty()) repeat(player, "item_attunement", 20, 140);
    }

    static void gatewayArrival(ServerPlayer player) {
        first(player, "gateway", "first_arrival", 30);
    }

    private static void onCharted(ResearchEvent.DiscoverConstellation event) {
        constellation(event.getPlayer(), "charted_constellation", event.getConstellation(), 18);
    }

    private static void onFocalPoint(ResearchEvent.MemorizedFocalPoint event) {
        constellation(event.getPlayer(), "charted_focal_point", event.getConstellation(), 12);
    }

    private static void onLumen(ResearchEvent.DiscoveredLumen event) {
        event.getLumen().getRegistryKey().ifPresent(key ->
                first(event.getPlayer(), "lumen_discovery", key.location().toString(), 15));
    }

    private static void onPlayerAttuned(ResearchEvent.AttunedConstellationSet event) {
        var attunedTo = event.getAttunedTo();
        if (attunedTo != null) constellation(event.getPlayer(), "player_attunement", attunedTo, 36);
    }

    private static void constellation(ServerPlayer player, String activity, BaseConstellation constellation, int xp) {
        var key = RegistriesAS.REGISTRY_CONSTELLATIONS.get().getKey(constellation);
        if (key != null) first(player, activity, key.toString(), xp);
    }

    private static void repeat(ServerPlayer player, String activity, int xp, int limit) {
        if (!GameplaySkillXp.eligible(player)) return;
        AstralProgress.reconcileEnrollment(player);
        GameplaySkillXp.repeated(player, AstralProgress.SKILL, activity, xp, limit);
    }

    private static void first(ServerPlayer player, String activity, String milestone, int xp) {
        if (!GameplaySkillXp.eligible(player)) return;
        AstralProgress.reconcileEnrollment(player);
        GameplaySkillXp.first(player, AstralProgress.SKILL, activity, milestone, xp);
    }
}
