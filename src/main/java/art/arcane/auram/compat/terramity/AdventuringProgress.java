package art.arcane.auram.compat.terramity;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.books.CarriedGuideOpened;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AdvancementEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.Set;
import java.util.UUID;

public final class AdventuringProgress {
    static final String MOD = "terramity";
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "adventuring");
    public static final ResourceLocation ICON = id("cardboard_necklace");
    private static final ResourceLocation GUIDE_ITEM = ResourceLocation.fromNamespaceAndPath("patchouli", "guide_book");
    private static final String GUIDE = "terramity:terramity_guidebook";
    private static final ResourceLocation FIRST_STEP = id("first_step_advancement");
    private static final ResourceLocation FAIRY_ADVANCEMENT = id("fairy_advancement");
    private static final String DATA = "auram.adventuring";
    private static final String BOSS_DAMAGE = DATA + ".damage";
    private static final long RECENT_BOSS_DAMAGE_TICKS = 1200;
    private static final Set<String> ORES = Set.of("nether_ruby_ore", "igneo_ruby_ore", "sapphire_ore",
            "deepslate_sapphire_ore", "topaz_ore", "deepslate_topaz_ore", "end_onyx_ore", "deepslate_dimlite_ore",
            "cosmic_ore", "deepslate_iridescent_ore", "daemonium_ore", "decayed_black_matter_ore", "deepslate_iridium_ore",
            "nether_iridium_ore", "end_iridium_ore", "stellar_remnant", "gaianite_cluster_ore", "profaned_ore");
    private static final Set<String> ROUNDS = Set.of("gold_round_projectile_projectile", "copper_round_projectile_projectile",
            "dimlite_round_projectile_projectile", "antimatter_round_projectile_projectile",
            "holy_round_projectile_no_gravity", "shadowflame_bullet_projectile", "exodium_round_projectile",
            "anti_gravity_round_projectile_projectile", "hellfire_pellet", "plague_pellet",
            "laser_projectile", "soul_laser_projectile", "rocket_projectile", "safe_rocket_projectile");
    private static final Set<String> BOSSES = Set.of("gob", "super_sniffer", "ultra_sniffer", "trial_guardian",
            "virtue", "enchanter_merlin", "sorceress_circe", "gundalf", "duskrok", "hellrok");

    private static PlayerSection<Enrollment> enrollment;

    private AdventuringProgress() {}

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Adventuring", "Explore Terramity, master its equipment, and bring down its great encounters.", ICON, 0xD8A676);
        CarriedGuideOpened.listen(AdventuringProgress::isGuide, AdventuringProgress::readGuide);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(AdventuringProgress::tick);
        bus.addListener(AdventuringProgress::crafted);
        bus.addListener(AdventuringProgress::smelted);
        bus.addListener(AdventuringProgress::advancement);
        bus.addListener(EventPriority.LOWEST, AdventuringProgress::broken);
        bus.addListener(EventPriority.LOWEST, AdventuringProgress::damaged);
        bus.addListener(EventPriority.LOWEST, AdventuringProgress::defeated);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("adventuring_enrollment", Enrollment.class, Enrollment::new);
        AdventuringAdaptations.register(registrar);
    }

    public static ResourceLocation id(String key) {
        return ResourceLocation.tryParse(key.contains(":") ? key : MOD + ":" + key);
    }

    private static boolean isGuide(ItemStack stack) {
        return GUIDE_ITEM.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                && stack.hasTag() && GUIDE.equals(stack.getTag().getString("patchouli:book"));
    }

    public static boolean has(ServerPlayer player, String proof) {
        return state(player).getBoolean(proof);
    }

    public static boolean qualifies(ServerPlayer player, String proof) {
        if (!proof.startsWith("gear/")) return has(player, proof);
        var key = id(proof.substring(5));
        var item = key == null ? Items.AIR : BuiltInRegistries.ITEM.get(key);
        return item != Items.AIR && (player.getOffhandItem().is(item)
                || player.getInventory().items.stream().anyMatch(stack -> stack.is(item))
                || player.getInventory().armor.stream().anyMatch(stack -> stack.is(item))
                || player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0);
    }

    public static boolean isOre(BlockState state) {
        var key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return MOD.equals(key.getNamespace()) && ORES.contains(key.getPath());
    }

    private static void readGuide(ServerPlayer player) {
        work(player, "book/held", 6, "reading", 0, 0);
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 20 != 0 || !GameplaySkillXp.eligible(player) || enrollment == null) return;
        var profile = AuramAdapt.profile(player);
        if (profile == null) return;
        var data = profile.section(enrollment);
        if (!data.checked) {
            data.checked = true;
            profile.requestSave();
            var necklace = BuiltInRegistries.ITEM.get(ICON);
            if (player.getStats().getValue(Stats.ITEM_CRAFTED.get(necklace)) > 0 || completed(player, FIRST_STEP))
                work(player, "craft/cardboard_necklace", 10, "crafting", 0, 0);
            if (completed(player, FAIRY_ADVANCEMENT))
                work(player, "fairy/captured", 12, "fairies", 0, 0);
        }
        if (!has(player, "discovery") && (isGuide(player.getMainHandItem()) || isGuide(player.getOffhandItem())))
            readGuide(player);
        if (!data.assigned && has(player, "discovery")) discover(player);
    }

    private static boolean completed(ServerPlayer player, ResourceLocation key) {
        var advancement = player.server.getAdvancements().getAdvancement(key);
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private static void advancement(AdvancementEvent.AdvancementEarnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var key = event.getAdvancement().getId();
        if (FIRST_STEP.equals(key)) work(player, "craft/cardboard_necklace", 10, "crafting", 0, 0);
        if (FAIRY_ADVANCEMENT.equals(key)) work(player, "fairy/captured", 12, "fairies", 0, 0);
    }

    private static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var stack = event.getCrafting();
        if (isGuide(stack)) {
            work(player, "book/crafted", 6, "reading", 0, 0);
            return;
        }
        var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (MOD.equals(key.getNamespace())) work(player, "craft/" + key.getPath(), 10, "crafting", 1, 18);
    }

    private static void smelted(PlayerEvent.ItemSmeltedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var key = BuiltInRegistries.ITEM.getKey(event.getSmelting().getItem());
        if (MOD.equals(key.getNamespace())) work(player, "smelt/" + key.getPath(), 7, "refining", 1, 12);
    }

    private static void broken(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || !isOre(event.getState())
                || !player.hasCorrectToolForDrops(event.getState())) return;
        var key = BuiltInRegistries.BLOCK.getKey(event.getState().getBlock());
        work(player, "ore/" + key.getPath(), 8, "prospecting", 1, 20);
        mark(player, "ore/any");
    }

    private static void damaged(LivingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)
                || !(event.getAmount() > 0) || player.level() != event.getEntity().level()) return;
        var target = event.getEntity();
        var key = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
        if (MOD.equals(key.getNamespace()) && BOSSES.contains(key.getPath())) {
            var root = target.getPersistentData();
            var hits = root.getCompound(BOSS_DAMAGE);
            hits.putLong(player.getStringUUID(), target.level().getGameTime());
            root.put(BOSS_DAMAGE, hits);
        }

        var direct = event.getSource().getDirectEntity();
        if (!(target instanceof Enemy) || !(direct instanceof Projectile projectile) || projectile.getOwner() != player) return;
        var ammunition = BuiltInRegistries.ENTITY_TYPE.getKey(projectile.getType());
        if (!MOD.equals(ammunition.getNamespace()) || !ROUNDS.contains(ammunition.getPath())) return;
        int bonus = AdventuringAdaptations.benefit(player, AdventuringAdaptations.Perk.MARK);
        event.setAmount(event.getAmount() * (1f + bonus / 100f));
        work(player, "round/" + ammunition.getPath(), 8, "marksmanship", 1, 18);
        mark(player, "round/landed");
    }

    private static void defeated(LivingDeathEvent event) {
        encounterDefeated(event.getEntity(), event.getSource());
    }

    public static void encounterDefeated(LivingEntity target, DamageSource source) {
        if (!(target.level() instanceof ServerLevel level)) return;
        var key = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
        if (!MOD.equals(key.getNamespace()) || !BOSSES.contains(key.getPath())) return;
        String proof = "boss/" + key.getPath();
        if (source.getEntity() instanceof ServerPlayer killer)
            work(killer, proof, 28, "encounters", 2, 16);
        var hits = target.getPersistentData().getCompound(BOSS_DAMAGE);
        long cutoff = level.getGameTime() - RECENT_BOSS_DAMAGE_TICKS;
        for (var hit : hits.getAllKeys()) {
            var player = level.getServer().getPlayerList().getPlayer(UUID.fromString(hit));
            if (player != null && player != source.getEntity() && player.level() == level && player.isAlive()
                    && hits.getLong(hit) >= cutoff) work(player, proof, 28, "encounters", 2, 16);
        }
    }

    private static void discover(ServerPlayer player) {
        var profile = enrollment == null ? null : AuramAdapt.profile(player);
        if (profile == null) return;
        var data = profile.section(enrollment);
        if (data.assigned) return;
        AuramSkills.assign(player, SKILL);
        data.assigned = true;
        GameplaySkillXp.first(player, SKILL, "discovery", MOD, 10);
        profile.requestSave();
    }

    public static void work(Player actor, String proof, int first, String activity, int repeat, int cap) {
        if (!(actor instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        var data = state(player);
        boolean known = data.getBoolean(proof);
        if (!known || !data.getBoolean("discovery")) {
            data.putBoolean("discovery", true);
            data.putBoolean(proof, true);
            save(player, data);
        }
        if (!AuramSkills.isAssigned(player, SKILL)) discover(player);
        GameplaySkillXp.first(player, SKILL, proof, proof, first);
        if (known && repeat > 0) {
            long now = player.level().getGameTime();
            String tick = "activity_tick/" + activity;
            if (!data.contains(tick) || data.getLong(tick) != now) {
                data.putLong(tick, now);
                save(player, data);
                GameplaySkillXp.repeated(player, SKILL, activity, repeat, cap);
            }
        }
    }

    public static void mark(Player actor, String proof) {
        if (!(actor instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        var data = state(player);
        if (data.getBoolean(proof)) return;
        data.putBoolean(proof, true);
        save(player, data);
    }

    private static CompoundTag state(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(DATA);
    }

    private static void save(ServerPlayer player, CompoundTag data) {
        var root = player.getPersistentData();
        var persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        persisted.put(DATA, data);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    private static final class Enrollment {
        private boolean checked;
        private boolean assigned;
    }
}
