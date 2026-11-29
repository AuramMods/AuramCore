package art.arcane.auram.compat.chef;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.AdvancementEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import vectorwing.farmersdelight.common.block.entity.container.CookingPotMenu;
import vectorwing.farmersdelight.common.item.SkilletItem;
import vectorwing.farmersdelight.common.registry.ModEffects;
import vectorwing.farmersdelight.common.registry.ModItems;

import java.util.Set;

public final class ChefProgress {
    public static final String MOD = "farmersdelight";
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "chef");
    public static final ResourceLocation ICON = id("cooking_pot");
    private static final String HISTORY = "auram.chef";
    private static final Set<String> STARTERS = Set.of("flint_knife", "iron_knife", "golden_knife", "diamond_knife",
            "netherite_knife", "skillet", "cutting_board", "cooking_pot", "stove", "organic_compost");
    private static final Set<String> NATIVE_WORK = Set.of("use_cutting_board", "use_skillet", "place_cooking_pot",
            "place_skillet", "place_organic_compost", "plant_rice", "place_feast", "harvest_ropelogged_tomato",
            "hit_raider_with_rotten_tomato", "plant_all_crops", "master_chef");
    private static PlayerSection<Enrollment> enrollment;

    private ChefProgress() {}

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Chef",
                "Grow ingredients, use Farmer’s Delight cookware, and prepare meals for the table.", ICON, 0xD5AB55);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(ChefProgress::crafted);
        bus.addListener(ChefProgress::advancement);
        bus.addListener(ChefProgress::tick);
        bus.addListener(ChefProgress::startUsing);
        bus.addListener(ChefProgress::finishedUsing);
        bus.addListener(ChefProgress::openedPot);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("chef_enrollment", Enrollment.class, Enrollment::new);
        ChefAdaptations.register(registrar);
    }

    public static ResourceLocation id(String value) {
        return value.indexOf(':') >= 0 ? ResourceLocation.tryParse(value) : ResourceLocation.tryBuild(MOD, value);
    }

    public static boolean isMealEffect(MobEffect effect) {
        return effect == ModEffects.COMFORT.get() || effect == ModEffects.NOURISHMENT.get();
    }

    private static void openedPot(PlayerContainerEvent.Open event) {
        if (event.getEntity() instanceof ServerPlayer player && GameplaySkillXp.eligible(player)
                && event.getContainer() instanceof CookingPotMenu menu
                && menu.blockEntity instanceof ChefPotOperator managed) {
            managed.auram$openFor(player);
        }
    }

    private static void startUsing(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getItem().getItem() instanceof SkilletItem)
                || event.getItem().getTag() == null || !event.getItem().getTag().contains("Cooking")) return;
        int percent = ChefAdaptations.benefit(player, ChefAdaptations.Perk.PAN);
        event.setDuration(ChefAdaptations.shorter(event.getDuration(), percent));
    }

    private static void finishedUsing(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        ItemStack stack = event.getItem();
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!MOD.equals(id.getNamespace()) || stack.getUseAnimation() == net.minecraft.world.item.UseAnim.NONE
                || stack.getItem() instanceof SkilletItem) return;
        work(player, "food/" + id.getPath(), 7, "tasting", 1, 20);
    }

    private static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var item = BuiltInRegistries.ITEM.getKey(event.getCrafting().getItem());
        if (!MOD.equals(item.getNamespace())) return;
        work(player, "craft/" + item.getPath(), STARTERS.contains(item.getPath()) ? 10 : 6, "crafting", 1, 20);
    }

    private static void advancement(AdvancementEvent.AdvancementEarnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) noteAdvancement(player, event.getAdvancement().getId());
    }

    private static void noteAdvancement(ServerPlayer player, ResourceLocation advancement) {
        if (!MOD.equals(advancement.getNamespace()) || !advancement.getPath().startsWith("main/")) return;
        String path = advancement.getPath().substring(5);
        if (NATIVE_WORK.contains(path)) work(player, "native/" + path, 10, "fieldwork", 0, 0);
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 20 != 0 || !GameplaySkillXp.eligible(player) || enrollment == null) return;
        var profile = AuramAdapt.profile(player);
        if (profile == null) return;
        var state = profile.section(enrollment);
        if (!state.checked) {
            state.checked = true;
            for (String starter : STARTERS) {
                var item = BuiltInRegistries.ITEM.get(id(starter));
                if (player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0) {
                    work(player, "craft/" + starter, 10, "crafting", 0, 0);
                }
            }
            for (String path : NATIVE_WORK) {
                var installed = player.server.getAdvancements().getAdvancement(id("main/" + path));
                if (installed != null && player.getAdvancements().getOrStartProgress(installed).isDone()) {
                    noteAdvancement(player, installed.getId());
                }
            }
        }
        if (has(player, "discovery")) discover(player);
    }

    public static void potMeal(ServerPlayer player, ItemStack meal) {
        if (meal.isEmpty()) return;
        work(player, "kitchen/pot", 9, "pot", 1, 12);
        String id = BuiltInRegistries.ITEM.getKey(meal.getItem()).toString();
        work(player, "meal/" + id, 9, "recipes", 1, 20);
    }

    public static ItemStack produce(BlockState state) {
        if (!(state.getBlock() instanceof CropBlock crop) || !crop.isMaxAge(state)) return ItemStack.EMPTY;
        var id = BuiltInRegistries.BLOCK.getKey(crop);
        if (!MOD.equals(id.getNamespace())) return ItemStack.EMPTY;
        return switch (id.getPath()) {
            case "cabbages" -> new ItemStack(ModItems.CABBAGE.get());
            case "onions" -> new ItemStack(ModItems.ONION.get());
            case "tomatoes" -> new ItemStack(ModItems.TOMATO.get());
            case "rice_panicles" -> new ItemStack(ModItems.RICE_PANICLE.get());
            default -> ItemStack.EMPTY;
        };
    }

    public static boolean harvest(ServerPlayer player, ItemStack produce) {
        if (!GameplaySkillXp.eligible(player)) return false;
        int chance = ChefAdaptations.benefit(player, ChefAdaptations.Perk.GARDEN);
        work(player, "farm/harvest", 9, "harvest", 0, 0);
        var crop = BuiltInRegistries.ITEM.getKey(produce.getItem());
        work(player, "harvest/" + crop.getPath(), 8, "harvest", 1, 20);
        return chance > 0 && player.getRandom().nextInt(100) < chance;
    }

    public static void work(ServerPlayer player, String proof, int first, String category, int repeat, int cap) {
        if (!GameplaySkillXp.eligible(player)) return;
        discover(player);
        boolean known = has(player, proof);
        remember(player, proof);
        GameplaySkillXp.first(player, SKILL, proof, proof, first);
        if (known && repeat > 0) GameplaySkillXp.repeated(player, SKILL, category, repeat, cap);
    }

    public static boolean has(ServerPlayer player, String key) {
        return player != null && player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG)
                .getCompound(HISTORY).getBoolean(key);
    }

    static boolean qualifies(ServerPlayer player, String key) {
        if (key.startsWith("gear/")) {
            var id = id(key.substring(5));
            var item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
            return item != Items.AIR && (player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0
                    || player.getStats().getValue(Stats.ITEM_PICKED_UP.get(item)) > 0 || player.getOffhandItem().is(item)
                    || player.getInventory().items.stream().anyMatch(stack -> stack.is(item)));
        }
        if (has(player, key)) return true;
        if (!key.startsWith("native/")) return false;
        var advancement = player.server.getAdvancements().getAdvancement(id("main/" + key.substring(7)));
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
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
            GameplaySkillXp.first(player, SKILL, "discovery", "farmers_delight_fieldwork", 10);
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
