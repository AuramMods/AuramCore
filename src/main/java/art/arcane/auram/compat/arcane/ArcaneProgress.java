package art.arcane.auram.compat.arcane;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.Set;

public final class ArcaneProgress {
    public static final String MOD = "forbidden_arcanus";
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "arcane");
    public static final ResourceLocation ICON = id("arcane_crystal");
    private static final String HISTORY = "auram.arcane";
    private static final String OWNER = "AuramArcaneOwner";
    private static final Set<ResourceLocation> PROSPECTING = Set.of(
            id("arcane_crystal_ore"), id("deepslate_arcane_crystal_ore"), id("runic_stone"),
            id("deepslate_runic_stone"), id("xpetrified_ore"), id("stella_arcanum"), id("gilded_darkstone"),
            id("auram:forbidden_arcanus_arcane_crystal_rock"), id("auram:forbidden_arcanus_deepslate_arcane_crystal_rock"),
            id("auram:forbidden_arcanus_xpetrified_rock"));
    private static final Set<String> STARTERS = Set.of("mundabitur_dust", "utrem_jar", "soul_extractor",
            "wooden_blacksmith_gavel", "stone_blacksmith_gavel", "iron_blacksmith_gavel",
            "clibano_core", "arcane_bone_meal", "deorum_ingot", "arcane_crystal_dust");
    private static PlayerSection<Enrollment> enrollment;

    private ArcaneProgress() {}

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Arcane",
                "Prospect arcane materials, work with essences, and master Forbidden & Arcanus rituals.", ICON, 0xBA9AEC);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addGenericListener(Entity.class, ArcaneFlightCounters::attach);
        bus.addListener(ArcaneProgress::crafted);
        bus.addListener(EventPriority.LOWEST, ArcaneProgress::mined);
        bus.addListener(ArcaneProgress::tick);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("arcane_enrollment", Enrollment.class, Enrollment::new);
        ArcaneAdaptations.register(registrar);
    }

    public static ResourceLocation id(String value) {
        return value.indexOf(':') >= 0 ? ResourceLocation.tryParse(value) : ResourceLocation.tryBuild(MOD, value);
    }

    public static void work(Player actor, String proof, int first, String category, int repeat, int cap) {
        if (!(actor instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        discover(player);
        boolean known = has(player, proof);
        remember(player, proof);
        GameplaySkillXp.first(player, SKILL, proof, proof, first);
        if (known && repeat > 0) GameplaySkillXp.repeated(player, SKILL, category, repeat, cap);
    }

    public static void establishOwner(BlockEntity machine, Player actor) {
        if (!(actor instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)
                || machine.getLevel() != player.serverLevel()) return;
        var data = machine.getPersistentData();
        if (data.hasUUID(OWNER)) return;
        data.putUUID(OWNER, player.getUUID());
        machine.setChanged();
    }

    public static ServerPlayer owner(BlockEntity machine) {
        var data = machine.getPersistentData();
        if (!data.hasUUID(OWNER) || !(machine.getLevel() instanceof ServerLevel level)) return null;
        return operator(level, data.getUUID(OWNER));
    }

    static ServerPlayer operator(ServerLevel level, java.util.UUID uuid) {
        var player = level.getServer().getPlayerList().getPlayer(uuid);
        return GameplaySkillXp.eligible(player) && player.serverLevel() == level ? player : null;
    }

    public static boolean has(ServerPlayer player, String key) {
        return player != null && player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG)
                .getCompound(HISTORY).getBoolean(key);
    }

    static boolean qualifies(ServerPlayer player, String key) {
        if (!key.startsWith("gear/")) return has(player, key);
        var id = id(key.substring(5));
        var item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
        return item != Items.AIR && (player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0
                || player.getStats().getValue(Stats.ITEM_PICKED_UP.get(item)) > 0 || player.getOffhandItem().is(item)
                || player.getInventory().items.stream().anyMatch(stack -> stack.is(item))
                || player.getInventory().armor.stream().anyMatch(stack -> stack.is(item)));
    }

    private static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var item = BuiltInRegistries.ITEM.getKey(event.getCrafting().getItem());
        if (!MOD.equals(item.getNamespace())) return;
        boolean starter = STARTERS.contains(item.getPath());
        if (starter || has(player, "discovery")) work(player, "make/" + item.getPath(), starter ? 7 : 5, "craft", 1, 20);
    }

    private static void mined(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || !player.hasCorrectToolForDrops(event.getState())) return;
        var block = BuiltInRegistries.BLOCK.getKey(event.getState().getBlock());
        if (PROSPECTING.contains(block)) work(player, "mine/" + block, 7, "prospecting", 1, 18);
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 20 != 0 || !GameplaySkillXp.eligible(player) || enrollment == null) return;
        var profile = AuramAdapt.profile(player);
        if (profile == null) return;
        var state = profile.section(enrollment);
        if (!state.checked) {
            state.checked = true;
            for (var ore : PROSPECTING) {
                var block = BuiltInRegistries.BLOCK.get(ore);
                if (block != Blocks.AIR && player.getStats().getValue(Stats.BLOCK_MINED.get(block)) > 0) {
                    work(player, "mine/" + ore, 7, "prospecting", 0, 0);
                }
            }
            for (String starter : STARTERS) {
                var item = BuiltInRegistries.ITEM.get(id(starter));
                if (item != Items.AIR && player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0) {
                    work(player, "make/" + starter, 7, "craft", 0, 0);
                }
            }
        }
        if (has(player, "discovery")) discover(player);
    }

    private static void discover(ServerPlayer player) {
        remember(player, "discovery");
        if (enrollment == null) return;
        var profile = AuramAdapt.profile(player);
        if (profile == null) return;
        var state = profile.section(enrollment);
        if (state.enrolled) return;
        var change = AuramSkills.assign(player, SKILL);
        if (change == AuramSkills.Change.CHANGED || change == AuramSkills.Change.UNCHANGED) {
            state.enrolled = true;
            GameplaySkillXp.first(player, SKILL, "discovery", "arcane_techniques", 10);
            profile.requestSave();
        }
    }

    private static void remember(ServerPlayer player, String key) {
        CompoundTag root = player.getPersistentData();
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag progress = persisted.getCompound(HISTORY);
        if (progress.getBoolean(key)) return;
        progress.putBoolean(key, true);
        persisted.put(HISTORY, progress);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    private static final class Enrollment {
        private boolean enrolled;
        private transient boolean checked;
    }
}
