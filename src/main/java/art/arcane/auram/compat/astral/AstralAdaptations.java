package art.arcane.auram.compat.astral;

import art.arcane.adapt.api.AdaptApi;
import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.asset.AssetBundle;
import art.arcane.adapt.api.content.AdaptationConfig;
import art.arcane.adapt.api.content.SimpleAdaptation;
import art.arcane.adapt.api.content.StatLines;
import art.arcane.adapt.api.event.AdaptationLearnEvent;
import art.arcane.adapt.api.text.MessageBundle;
import art.arcane.adapt.mod.platform.entity.ModPlayerRef;
import art.arcane.adapt.platform.event.Handle;
import art.arcane.adapt.platform.value.Id;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import hellfirepvp.astralsorcery.common.constellation.BaseConstellation;
import hellfirepvp.astralsorcery.common.constellation.level.LevelSkyHandler;
import hellfirepvp.astralsorcery.common.lib.ItemsAS;
import hellfirepvp.astralsorcery.common.research.ResearchTier;
import hellfirepvp.astralsorcery.common.tile.TileAltar;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.BlockHitResult;

public final class AstralAdaptations {
    private static final Id SKILL = Id.parse(AstralProgress.SKILL.toString());

    private AstralAdaptations() {}

    enum Ability {
        SURVEYOR("sky_surveyor", "Sky Surveyor", "wand",
                "Sneak with a Resonating Wand and look at an Astral altar to inspect it. Reach Illumination.",
                "Structure and sky from 5 blocks", "Adds the focus from 8 blocks",
                "Adds your active craft progress from 12 blocks"),
        NIGHT_READER("night_reader", "Night Reader", "astrolabe",
                "Sneak with an Astrolabe under a clear night sky to read which discovered constellations are active. Trace a constellation.",
                "Lists up to one constellation", "Lists up to three constellations", "Lists up to five constellations"),
        INFUSION("precision_infusion", "Precision Infusion", "resonating_gem",
                "Finish your own Starlight Infuser recipes sooner. Complete an infusion.",
                "10% shorter infusions", "18% shorter infusions", "25% shorter infusions"),
        FACET("facet_keeper", "Facet Keeper", "rock_crystal",
                "Reduce durability wear when you use Astral crystal or iridescent tools. Obtain a Rock Crystal and reach Illumination.",
                "10% less wear", "20% less wear", "30% less wear"),
        GATEWAY("gateway_stride", "Gateway Stride", "celestial_gateway",
                "Arrive through an Astral Celestial Gateway with a short burst of Speed I. Make a successful gateway trip.",
                "3 seconds of Speed I", "5 seconds of Speed I", "7 seconds of Speed I"),
        MOMENTUM("astral_momentum", "Astral Momentum", "constellation_paper",
                "Earn more native Astral perk XP while attuned under a clear night sky. Attune yourself to a constellation.",
                "5% more native perk XP", "10% more native perk XP", "15% more native perk XP");

        final Id id;
        final String name;
        final Id icon;
        final String description;
        final String[] ranks;

        Ability(String path, String name, String icon, String description, String... ranks) {
            this.id = Id.of("auram", "astrosorcerer/" + path);
            this.name = name;
            this.icon = Id.of(AstralProgress.ASTRA, icon);
            this.description = description;
            this.ranks = ranks;
        }
    }

    static void register(ContentRegistrar registrar) {
        var messages = MessageBundle.builder();
        for (Ability ability : Ability.values()) {
            String prefix = "adaptation." + ability.id.path().replace('/', '.');
            messages.message(prefix + ".name", ability.name);
            messages.message(prefix + ".description", ability.description);
            registrar.adaptation(SKILL, ability.id, () -> new AstralPerk(ability));
        }
        registrar.messages(messages.build());
        registrar.assets(AssetBundle.resources(AstralAdaptations.class, "adapt-assets/astral"));
        registrar.listener(new Unlocks());
    }

    private static boolean qualifies(ServerPlayer player, Ability ability) {
        if (!AstralProgress.eligible(player)) return false;
        return switch (ability) {
            case SURVEYOR -> AstralProgress.hasTier(player, ResearchTier.ILLUMINATION);
            case NIGHT_READER -> !AstralProgress.research(player).getSeenConstellations().isEmpty();
            case INFUSION -> AstralProgress.flag(player, "infused");
            case FACET -> AstralProgress.hasTier(player, ResearchTier.ILLUMINATION)
                    && AstralProgress.advancement(player, AstralProgress.id("rock_crystal"));
            case GATEWAY -> AstralProgress.flag(player, "gateway");
            case MOMENTUM -> AstralProgress.research(player).wasOnceAttuned();
        };
    }

    private static int rank(ServerPlayer player, Ability ability) {
        if (!AstralProgress.eligible(player)) return 0;
        var profile = AuramAdapt.profile(player);
        if (profile == null || !AuramSkills.permits(profile, SKILL)) return 0;
        var perk = AdaptApi.content().adaptation(ability.id).orElse(null);
        if (perk == null) return 0;
        int level = perk.getActiveLevel(profile.player());
        return level > 0 && qualifies(player, ability) ? Math.min(level, ability.ranks.length) : 0;
    }

    static void inspect(ServerPlayer player) {
        if (holds(player, ItemsAS.WAND.get())) {
            int rank = rank(player, Ability.SURVEYOR);
            if (rank > 0) survey(player, rank);
        } else if (holds(player, ItemsAS.ASTROLABE.get()) && openNight(player)) {
            int rank = rank(player, Ability.NIGHT_READER);
            if (rank > 0) readNight(player, rank);
        }
    }

    private static boolean holds(ServerPlayer player, Item item) {
        return player.getMainHandItem().is(item) || player.getOffhandItem().is(item);
    }

    private static boolean openNight(ServerPlayer player) {
        var level = player.serverLevel();
        var eyes = player.blockPosition().above();
        return level.dimensionType().hasSkyLight() && level.isNight() && level.canSeeSky(eyes)
                && !level.isRaining() && !level.isThundering();
    }

    private static void survey(ServerPlayer player, int rank) {
        int range = switch (rank) {
            case 3 -> 12;
            case 2 -> 8;
            default -> 5;
        };
        if (!(player.pick(range, 1.0F, false) instanceof BlockHitResult hit)
                || hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS
                || !player.serverLevel().hasChunkAt(hit.getBlockPos())
                || !(player.serverLevel().getBlockEntity(hit.getBlockPos()) instanceof TileAltar altar)) return;
        var data = altar.getTileData();
        MutableComponent report = Component.translatable("auram.astral.survey.structure",
                        state(data.hasStructure(), "ready", "incomplete"))
                .append(" · ").append(Component.translatable("auram.astral.survey.sky",
                        state(data.hasSky(), "clear", "obstructed")));
        if (rank >= 2) {
            var focus = data.getFocusedConstellation().map(BaseConstellation::getColoredName)
                    .orElseGet(() -> Component.translatable("auram.astral.survey.unfocused"));
            report.append(" · ").append(Component.translatable("auram.astral.survey.focus", focus));
        }
        if (rank == 3) {
            data.getActiveRecipe().filter(active -> player.getUUID().equals(active.getPlayerUUID())).ifPresent(active ->
                    active.getRecipe(player.level()).ifPresent(recipe -> {
                        int percent = (int) Math.min(100L, 100L * active.getProgressTick() / Math.max(1, recipe.getDuration()));
                        report.append(" · ").append(Component.translatable("auram.astral.survey.progress", percent));
                    }));
        }
        player.displayClientMessage(report, true);
    }

    private static Component state(boolean value, String positive, String negative) {
        return Component.translatable("auram.astral.survey." + (value ? positive : negative));
    }

    private static void readNight(ServerPlayer player, int rank) {
        var seen = AstralProgress.research(player).getSeenConstellations();
        LevelSkyHandler.getContext(player.level()).ifPresent(context -> {
            var active = context.getConstellationHandler().getActiveConstellations().stream()
                    .filter(seen::contains).sorted().limit(2L * rank - 1).toList();
            if (active.isEmpty()) {
                player.displayClientMessage(Component.translatable("auram.astral.night.none"), true);
                return;
            }
            MutableComponent list = Component.empty();
            for (BaseConstellation constellation : active) {
                if (!list.getSiblings().isEmpty()) list.append(", ");
                list.append(constellation.getColoredName());
            }
            player.displayClientMessage(Component.translatable("auram.astral.night.visible", list), true);
        });
    }

    public static int infusionDuration(ServerPlayer player, int duration) {
        int reduction = switch (rank(player, Ability.INFUSION)) {
            case 3 -> 25;
            case 2 -> 18;
            case 1 -> 10;
            default -> 0;
        };
        return duration - (int) ((long) duration * reduction / 100);
    }

    public static int crystalWear(ServerPlayer player, int damage) {
        if (damage <= 0 || player.isCreative()) return damage;
        int rank = rank(player, Ability.FACET);
        if (rank == 0) return damage;
        var state = AstralProgress.data(player);
        long savedTenths = (long) damage * rank + state.getInt("crystal_wear_remainder");
        state.putInt("crystal_wear_remainder", (int) (savedTenths % 10));
        AstralProgress.save(player, state);
        return damage - (int) (savedTenths / 10);
    }

    public static void gatewayArrival(ServerPlayer player) {
        if (!AstralProgress.eligible(player)) return;
        AstralProgress.mark(player, "gateway");
        int rank = rank(player, Ability.GATEWAY);
        if (rank > 0) player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, (1 + 2 * rank) * 20));
    }

    public static double nightPerkExperience(ServerPlayer player, double amount) {
        if (amount <= 0.0 || !AstralProgress.eligible(player) || !openNight(player)
                || !AstralProgress.research(player).isAttuned()) return amount;
        int rank = rank(player, Ability.MOMENTUM);
        return amount * (1.0 + rank * 0.05);
    }

    public static final class Unlocks {
        @Handle
        public void beforeLearn(AdaptationLearnEvent event) {
            if (!SKILL.equals(event.skill()) || event.forced() || !(event.player() instanceof ModPlayerRef reference)) return;
            for (Ability ability : Ability.values()) {
                if (ability.id.equals(event.adaptation()) && !qualifies(reference.handle(), ability)) {
                    event.setCancelled(true);
                    reference.handle().displayClientMessage(Component.literal(ability.description), true);
                    return;
                }
            }
        }
    }

    private static final class AstralPerk extends SimpleAdaptation<RankedConfig> {
        private final Ability ability;

        private AstralPerk(Ability ability) {
            super(ability.id);
            this.ability = ability;
            registerConfiguration(RankedConfig.class);
            setIcon(ability.icon);
        }

        @Override
        public void addStats(int level, StatLines lines) {
            lines.addLore(ability.ranks[Math.max(0, Math.min(level - 1, ability.ranks.length - 1))]);
        }
    }

    public static final class RankedConfig extends AdaptationConfig {
        public RankedConfig() {
            initialCost = 1;
            baseCost = 2;
            maxLevel = 3;
        }
    }
}
