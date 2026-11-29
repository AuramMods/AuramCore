package art.arcane.auram.compat.aquaculture;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import com.teammetallurgy.aquaculture.api.AquacultureAPI;
import com.teammetallurgy.aquaculture.api.fishing.Hooks;
import com.teammetallurgy.aquaculture.entity.AquaFishingBobberEntity;
import com.teammetallurgy.aquaculture.item.AquaFishingRodItem;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.brewing.PlayerBrewedPotionEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.Set;
import java.util.UUID;

public final class FishingProgress {
    public static final String MOD = "aquaculture";
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "fishing");
    public static final ResourceLocation ICON = id("iron_fishing_rod");
    public static final String BREWED = "auram_aquaculture_brew";
    private static final String DATA = "auram.fishing";
    private static final UUID CURRENT_RIDER = UUID.fromString("73de4410-edb6-4662-991c-3234426abe18");
    private static final Set<String> STARTER = Set.of("iron_fishing_rod", "gold_fishing_rod", "diamond_fishing_rod",
            "neptunium_fishing_rod", "tackle_box", "worm_farm");
    private static final Set<String> JUNK = Set.of("driftwood", "fish_bones", "tin_can", "box", "lockbox",
            "treasure_chest", "goldfish", "message_in_a_bottle", "algae");
    private static final Set<String> INLAND = Set.of("smallmouth_bass", "bluegill", "brown_trout", "carp", "catfish",
            "gar", "minnow", "muskellunge", "perch", "rainbow_trout");
    private static final Set<String> ARID = Set.of("bayad", "boulti", "capitaine", "synodontis");
    private static final Set<String> JUNGLE = Set.of("arapaima", "piranha", "tambaqui", "arrau_turtle");
    private static final Set<String> COAST = Set.of("atlantic_herring", "atlantic_halibut", "red_grouper", "tuna", "jellyfish");
    private static final Set<String> COLD = Set.of("atlantic_cod", "blackfish", "pacific_halibut", "pollock", "rainbow_trout", "pink_salmon");
    private static final TagKey<Biome> DRY_BIOME = tag("is_dry");
    private static final TagKey<Biome> COLD_BIOME = tag("is_cold");
    private static final TagKey<Biome> SWAMP_BIOME = tag("is_swamp");
    private static final TagKey<Biome> MUSHROOM_BIOME = tag("is_mushroom");
    private static PlayerSection<Enrollment> enrollment;

    private FishingProgress() {}

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Fishing", "Rig rods, survey fishing waters, and work Neptunium gear.", ICON, 0x54C9C2);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(FishingProgress::tick);
        bus.addListener(FishingProgress::crafted);
        bus.addListener(FishingProgress::smelted);
        bus.addListener(FishingProgress::brewed);
        bus.addListener(EventPriority.LOWEST, FishingProgress::ate);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("fishing_enrollment", Enrollment.class, Enrollment::new);
        FishingAdaptations.register(registrar);
    }

    public static ResourceLocation id(String name) {
        return ResourceLocation.tryParse(name.contains(":") ? name : MOD + ":" + name);
    }

    private static TagKey<Biome> tag(String name) {
        return TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("forge", name));
    }

    public static boolean is(ItemStack stack, String id) {
        return id(id).equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    private static String nativeItem(ItemStack stack) {
        var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return MOD.equals(key.getNamespace()) ? key.getPath() : "";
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

    public static void caught(FishingHook bobber, ItemStack loot, ItemStack rod) {
        if (loot.isEmpty() || !(bobber.getPlayerOwner() instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        String name = nativeItem(loot);
        boolean aquacultureRod = bobber instanceof AquaFishingBobberEntity;
        if (!aquacultureRod && name.isEmpty()) return;
        work(player, "catch/landed", 8, "casts", 2, 40);
        if (JUNK.contains(name)) work(player, "catch/junk", 7, "finds", 1, 10);
        if (filledBounty(loot)) work(player, "treasure/bounty", 26, "treasure", 0, 0);
        if ("neptunium_nugget".equals(name)) work(player, "treasure/nugget", 10, "treasure", 0, 0);
        if (!name.isEmpty()) {
            if (AquacultureAPI.FISH_DATA.hasWeight(loot.getItem())) work(player, "catch/fish", 9, "survey", 0, 0);
            survey(player, bobber.level().getBiome(bobber.blockPosition()), name);
        }

        if (bobber instanceof AquaFishingBobberEntity aqua) {
            if (loot.is(net.minecraft.tags.ItemTags.FISHES)) work(player, "catch/aqua_rod", 10, "casts", 0, 0);
            if (aqua.hasHook()) {
                work(player, "tackle/fitted", 8, "tackle", 0, 0);
                work(player, "catch/hook", 8, "tackle", 0, 0);
                var hook = aqua.getHook();
                if (hook == Hooks.LIGHT || hook == Hooks.HEAVY || hook == Hooks.DOUBLE || hook == Hooks.REDSTONE || hook == Hooks.NOTE)
                    work(player, "catch/special_hook", 9, "tackle", 0, 0);
                if (hook == Hooks.NETHER_STAR) work(player, "catch/nether_star", 14, "tackle", 0, 0);
            }
            var bait = AquaFishingRodItem.getBait(rod);
            if (!bait.isEmpty()) work(player, "catch/baited", 9, "tackle", 0, 0);
            if (is(bait, "leech") || is(bait, "minnow"))
                work(player, "catch/other_bait", 8, "tackle", 0, 0);
            String fishRod = nativeItem(rod);
            if ("gold_fishing_rod".equals(fishRod) || "diamond_fishing_rod".equals(fishRod))
                work(player, "catch/quality_rod", 8, "tackle", 0, 0);
            if ("neptunium_fishing_rod".equals(fishRod))
                work(player, "catch/neptunium_rod", 14, "tackle", 0, 0);
        }
    }

    private static void survey(ServerPlayer player, Holder<Biome> biome, String fish) {
        String receipt = null;
        boolean coast = biome.is(BiomeTags.IS_BEACH) || biome.is(BiomeTags.IS_OCEAN);
        if (coast && biome.is(COLD_BIOME) && COLD.contains(fish)) receipt = "cold";
        else if (coast && COAST.contains(fish)) receipt = "coast";
        else if (biome.is(DRY_BIOME) && !biome.is(COLD_BIOME) && ARID.contains(fish)) receipt = "arid";
        else if (biome.is(BiomeTags.IS_JUNGLE) && JUNGLE.contains(fish)) receipt = "jungle";
        else if (biome.is(SWAMP_BIOME) && ("leech".equals(fish) || "box_turtle".equals(fish))) receipt = "swamp";
        else if (biome.is(MUSHROOM_BIOME) && ("red_shrooma".equals(fish) || "brown_shrooma".equals(fish))) receipt = "mushroom";
        else if (!coast && INLAND.contains(fish)) receipt = "inland";
        if (receipt != null) {
            work(player, "survey/" + receipt, 12, "survey", 0, 0);
            work(player, "species/" + fish, 3, "species", 0, 0);
        }
    }

    public static boolean dyed(ItemStack stack) {
        return stack.getItem() instanceof DyeableLeatherItem dyeable && dyeable.hasCustomColor(stack);
    }

    private static boolean filledBounty(ItemStack stack) {
        if (!is(stack, "neptunes_bounty")) return false;
        var contents = stack.getTagElement("BlockEntityTag");
        return contents != null && !contents.getList("Items", Tag.TAG_COMPOUND).isEmpty();
    }

    private static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        String item = nativeItem(event.getCrafting());
        if (item.isEmpty()) return;
        if (STARTER.contains(item) || item.startsWith("neptunium_") || item.endsWith("_hook") || item.endsWith("_fillet_knife"))
            work(player, "craft/" + item, 7, "rig_crafting", 1, 12);
        switch (item) {
            case "fish_fillet_raw" -> {
                work(player, "galley/fillet", 10, "cooking", 1, 16);
                var ingredients = event.getInventory();
                for (int slot = 0; slot < ingredients.getContainerSize(); slot++) {
                    if (is(ingredients.getItem(slot), "neptunium_fillet_knife")) {
                        work(player, "galley/neptunium_fillet", 13, "cooking", 0, 0);
                        break;
                    }
                }
            }
            case "sushi" -> work(player, "galley/sushi", 10, "cooking", 1, 16);
            case "turtle_soup" -> work(player, "galley/soup", 10, "cooking", 1, 16);
        }
    }

    private static void smelted(PlayerEvent.ItemSmeltedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && is(event.getSmelting(), "fish_fillet_cooked"))
            work(player, "galley/cooked", 8, "cooking", 1, 16);
    }

    private static void brewed(PlayerBrewedPotionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getStack().hasTag()
                && event.getStack().getTag().getBoolean(BREWED)) {
            work(player, "galley/brew", 12, "brew", 2, 10);
        }
    }

    private static void ate(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !isGalleyFood(event.getItem())) return;
        work(player, "galley/meal", 7, "meals", 1, 12);
        int amount = FishingAdaptations.benefit(player, FishingAdaptations.Perk.GALLEY);
        if (amount > 0) {
            var food = player.getFoodData();
            food.setSaturation(Math.min(food.getFoodLevel(), food.getSaturationLevel() + amount * 0.5F));
        }
    }

    private static boolean isGalleyFood(ItemStack stack) {
        return is(stack, "fish_fillet_cooked") || is(stack, "sushi") || is(stack, "turtle_soup");
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || enrollment == null) return;
        boolean eligible = GameplaySkillXp.eligible(player);
        if (player.tickCount % 20 == 0 && eligible) checkDiscovery(player);
        updateDiving(player, eligible);
    }

    private static void checkDiscovery(ServerPlayer player) {
        var profile = AuramAdapt.profile(player);
        if (profile == null) return;
        var data = profile.section(enrollment);
        if (!data.checked) {
            data.checked = true;
            for (String starter : STARTER) {
                var item = BuiltInRegistries.ITEM.get(id(starter));
                if (player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0)
                    work(player, "craft/" + starter, 7, "rig_crafting", 0, 0);
            }
        }
        if (!has(player, "treasure/bounty") && (filledBounty(player.getOffhandItem())
                || player.getInventory().items.stream().anyMatch(FishingProgress::filledBounty))) {
            work(player, "treasure/bounty", 26, "treasure", 0, 0);
        }
        if (!data.assigned && has(player, "discovery")) discover(player);
    }

    private static void updateDiving(ServerPlayer player, boolean eligible) {
        boolean submerged = eligible && player.isEyeInFluid(FluidTags.WATER);
        boolean boots = submerged && is(player.getItemBySlot(EquipmentSlot.FEET), "neptunium_boots");
        if (boots && player.tickCount % 20 == 0 && player.hasEffect(MobEffects.WATER_BREATHING)
                && is(player.getItemBySlot(EquipmentSlot.CHEST), "neptunium_chestplate")) {
            work(player, "deepwater/dive", 14, "diving", 0, 0);
        }

        var swim = player.getAttribute(ForgeMod.SWIM_SPEED.get());
        if (swim == null) return;
        int rank = boots ? FishingAdaptations.benefit(player, FishingAdaptations.Perk.CURRENT) : 0;
        double bonus = rank / 10.0;
        var modifier = swim.getModifier(CURRENT_RIDER);
        if (modifier != null) {
            if (modifier.getAmount() == bonus) return;
            swim.removeModifier(CURRENT_RIDER);
        }
        if (rank > 0) swim.addTransientModifier(new AttributeModifier(CURRENT_RIDER, "Fishing Current Rider",
                bonus, AttributeModifier.Operation.ADDITION));
    }

    private static void discover(ServerPlayer player) {
        var profile = enrollment == null ? null : AuramAdapt.profile(player);
        if (profile == null) return;
        var data = profile.section(enrollment);
        if (data.assigned) return;
        var result = AuramSkills.assign(player, SKILL);
        if (result == AuramSkills.Change.CHANGED || result == AuramSkills.Change.UNCHANGED) {
            data.assigned = true;
            GameplaySkillXp.first(player, SKILL, "discovery", "fishing", 10);
            profile.requestSave();
        }
    }

    public static void work(Player actor, String proof, int first, String activity, int repeat, int cap) {
        if (!(actor instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        var data = state(player);
        boolean known = data.getBoolean(proof);
        if (!known || !data.getBoolean("discovery")) {
            data.putBoolean("discovery", true);
            data.putBoolean(proof, true);
            var root = player.getPersistentData();
            var persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
            persisted.put(DATA, data);
            root.put(Player.PERSISTED_NBT_TAG, persisted);
        }
        if (!AuramSkills.isAssigned(player, SKILL)) discover(player);
        GameplaySkillXp.first(player, SKILL, proof, proof, first);
        if (known && repeat > 0) {
            long now = player.server.overworld().getGameTime();
            String tick = "activity_tick/" + activity;
            if (!data.contains(tick) || data.getLong(tick) != now) {
                data.putLong(tick, now);
                GameplaySkillXp.repeated(player, SKILL, activity, repeat, cap);
            }
        }
    }

    private static CompoundTag state(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(DATA);
    }

    private static final class Enrollment {
        private boolean assigned;
        private transient boolean checked;
    }
}
