package art.arcane.auram.compat.rootsclassic;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.books.CarriedGuideOpened;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import elucent.rootsclassic.Const;
import elucent.rootsclassic.block.altar.AltarBlockEntity;
import elucent.rootsclassic.capability.RootsCapabilityManager;
import elucent.rootsclassic.component.ComponentBase;
import elucent.rootsclassic.component.ComponentBaseRegistry;
import elucent.rootsclassic.item.CrystalStaffItem;
import elucent.rootsclassic.recipe.RitualRecipe;
import elucent.rootsclassic.registry.RootsRecipes;
import elucent.rootsclassic.ritual.rituals.RitualCrafting;
import elucent.rootsclassic.ritual.rituals.RitualImbuer;
import elucent.rootsclassic.ritual.rituals.RitualSacrifice;
import elucent.rootsclassic.ritual.rituals.RitualSummoning;
import elucent.rootsclassic.util.RootsUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class DruidProgress {
    public static final String MOD = "rootsclassic";
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "druid");
    public static final ResourceLocation ICON = id("runic_tablet");
    private static final String DATA = "auram.druid";
    private static final String ACTOR = DATA + ".actor";
    private static final String RECIPE = DATA + ".ritual";
    private static final Set<String> STARTER_ITEMS = Set.of("runic_tablet", "bark_knife", "mortar", "imbuer", "altar");
    private static final Set<String> BARK_MODIFIERS = Set.of("spikes", "forceful", "holy", "aquatic", "shadowstep");
    private static PlayerSection<Enrollment> enrollment;

    private DruidProgress() {}

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Druid", "Practice Roots Classic foraging, spellcraft, and standing-stone rituals.", ICON, 0xA6C66C);
        CarriedGuideOpened.listen(DruidProgress::isGuide, DruidProgress::discover);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(DruidProgress::tick);
        bus.addListener(DruidProgress::crafted);
        bus.addListener(DruidProgress::finishedFood);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("druid_enrollment", Enrollment.class, Enrollment::new);
        DruidAdaptations.register(registrar);
    }

    public static ResourceLocation id(String name) {
        return ResourceLocation.tryParse(name.contains(":") ? name : MOD + ":" + name);
    }

    public static boolean isGuide(ItemStack stack) {
        return ICON.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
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

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || enrollment == null || player.tickCount % 20 != 0 || !GameplaySkillXp.eligible(player)) return;
        var profile = AuramAdapt.profile(player);
        if (profile == null) return;
        var data = profile.section(enrollment);
        if (!data.checked) {
            data.checked = true;
            for (String name : STARTER_ITEMS) {
                var item = BuiltInRegistries.ITEM.get(id(name));
                if (player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0)
                    work(player, "craft/" + name, 7, "crafting", 0, 0);
            }
            if (!has(player, "discovery") && acceptsBoundEquipment(player))
                work(player, "equipment/familiar", 6, "discovery", 0, 0);
        }
        if (!has(player, "discovery") && (isGuide(player.getMainHandItem()) || isGuide(player.getOffhandItem())))
            work(player, "tablet/held", 6, "reading", 0, 0);
        if (has(player, "discovery")) discover(player);
    }

    private static boolean acceptsBoundEquipment(ServerPlayer player) {
        for (ItemStack stack : player.getInventory().items) {
            if ("staff".equals(nativeItem(stack)) && namedSpell(stack) != null) return true;
            if (stack.getItem() instanceof CrystalStaffItem && crystalSpells(stack) > 0) return true;
        }
        return false;
    }

    private static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        String name = nativeItem(event.getCrafting());
        if (!name.isEmpty()) work(player, "craft/" + name, 7, "crafting", 1, 14);
    }

    private static void finishedFood(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        String name = nativeItem(event.getItem());
        if (event.getItem().isEdible() && !name.isEmpty() && !"healing_poultice".equals(name))
            work(player, "food/" + name, 6, "food", 1, 10);
    }

    public static void powder(Player player, ItemStack stack) {
        var component = namedSpell(stack);
        if (!"spell_powder".equals(nativeItem(stack)) || component == null) return;
        work(player, "powder/completed", 12, "mortar", 1, 16);
        work(player, "powder/" + component.getPath(), 8, "spell_design", 0, 0);
        var tag = stack.getTag();
        int modifiers = tag.getInt(Const.NBT_POTENCY) + tag.getInt(Const.NBT_EFFICIENCY) + tag.getInt(Const.NBT_SIZE);
        if (modifiers > 0) work(player, "powder/modified", 10, "spell_design", 0, 0);
        if (modifiers >= 3) work(player, "powder/three", 14, "spell_design", 0, 0);
    }

    public static ResourceLocation namedSpell(ItemStack stack) {
        if (!stack.hasTag()) return null;
        var key = ResourceLocation.tryParse(stack.getTag().getString(Const.NBT_EFFECT));
        return key != null && ComponentBaseRegistry.COMPONENTS.get().getValue(key) != null ? key : null;
    }

    public static void cast(Entity caster, ItemStack staff, ComponentBase spell, double efficiency) {
        if (!(caster instanceof ServerPlayer player)) return;
        boolean crystal = staff.getItem() instanceof CrystalStaffItem;
        var effect = crystal ? ResourceLocation.tryParse(CrystalStaffItem.getEffect(staff)) : namedSpell(staff);
        if (effect == null) return;
        int refund = DruidAdaptations.benefit(player, DruidAdaptations.Perk.TERRA);
        if (refund > 0) {
            float paid = spell.getManaCost() / ((float) efficiency + 1.0f);
            player.getCapability(RootsCapabilityManager.MANA_CAPABILITY).ifPresent(terra ->
                    terra.setMana(terra.getMana() + paid * refund / 100.0f));
        }
        work(player, "cast/completed", 10, "spells", 1, 18);
        work(player, crystal ? "cast/crystal" : "cast/wood", crystal ? 14 : 8, "staff", 0, 0);
        work(player, "cast/" + effect.getPath(), 9, "named_spell", 0, 0);
    }

    public static void mutation(Player player, BlockState result) {
        String flower = nativeItem(new ItemStack(result.getBlock()));
        if (!flower.isEmpty()) work(player, "mutation/" + flower, 16, "mutation", 2, 14);
    }

    public static void setActor(BlockEntity device, Player operator) {
        if (device.getLevel() == null || device.getLevel().isClientSide) return;
        var data = device.getPersistentData();
        if (operator instanceof ServerPlayer player && GameplaySkillXp.eligible(player)) data.putUUID(ACTOR, player.getUUID());
        else data.remove(ACTOR);
        device.setChanged();
    }

    public static ServerPlayer actor(BlockEntity device) {
        var data = device.getPersistentData();
        if (!(device.getLevel() instanceof ServerLevel level) || !data.hasUUID(ACTOR)) return null;
        var player = level.getServer().getPlayerList().getPlayer(data.getUUID(ACTOR));
        return player != null && GameplaySkillXp.eligible(player) ? player : null;
    }

    public static void ritualStarted(AltarBlockEntity altar, Player operator) {
        if (altar.getLevel() == null || altar.getLevel().isClientSide || altar.getRitualCurrent() == null) return;
        setActor(altar, operator);
        altar.getPersistentData().putString(RECIPE, altar.getRitualCurrent().getId().toString());
    }

    public static void resumeRitual(AltarBlockEntity altar, Level level) {
        if (altar.getProgress() <= 0 || altar.getRitualCurrent() != null) return;
        List<ItemStack> inputs = new ArrayList<>();
        for (int slot = 0; slot < altar.inventory.getSlots(); slot++) {
            var stack = altar.inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) inputs.add(stack);
        }
        var data = altar.getPersistentData();
        var key = data.contains(RECIPE) ? ResourceLocation.tryParse(data.getString(RECIPE)) : null;
        var matching = level.getRecipeManager().getAllRecipesFor(RootsRecipes.RITUAL_RECIPE_TYPE.get()).stream()
                .filter(recipe -> (key == null || recipe.getId().equals(key)) && RootsUtil.matchesIngredients(inputs, recipe.getIngredients()))
                .filter(recipe -> savedIncenseMatches(recipe, altar.getIncenses())).limit(2).toList();
        if (matching.size() == 1) {
            altar.setRitualCurrent(matching.get(0));
        } else {
            altar.setProgress(0);
            clearRitual(altar);
            level.sendBlockUpdated(altar.getBlockPos(), altar.getBlockState(), altar.getBlockState(), 3);
        }
    }

    private static <C> boolean savedIncenseMatches(RitualRecipe<C> recipe, List<ItemStack> incenses) {
        return recipe.effect.incenseMatches(incenses, recipe);
    }

    public static void clearRitual(AltarBlockEntity altar) {
        altar.getPersistentData().remove(RECIPE);
        setActor(altar, null);
    }

    public static void ritualDispatched(AltarBlockEntity altar) {
        var recipe = altar.getRitualCurrent();
        if (recipe != null && !(recipe.effect instanceof RitualCrafting || recipe.effect instanceof RitualSummoning
                || recipe.effect instanceof RitualImbuer || recipe.effect instanceof RitualSacrifice)) {
            ritual(actor(altar), recipe);
        }
    }

    public static void ritualResult(Level world, BlockPos pos, Entity result) {
        if (!(world.getBlockEntity(pos) instanceof AltarBlockEntity altar) || altar.getRitualCurrent() == null) return;
        var operator = actor(altar);
        ritual(operator, altar.getRitualCurrent());
        if (result instanceof ItemEntity entity) {
            var item = entity.getItem();
            var name = nativeItem(item);
            if (name.endsWith("_standing_stone") && !name.equals("aesthetic_standing_stone"))
                work(operator, "stone/powered", 12, "ritual_stone", 0, 0);
            if ("engraved_blade".equals(name) && item.hasTag()
                    && BARK_MODIFIERS.stream().anyMatch(mark -> item.getTag().getInt(mark) > 0))
                work(operator, "blade/inscribed", 16, "ritual_blade", 0, 0);
            if (item.getItem() instanceof CrystalStaffItem && crystalSpells(item) >= 2)
                work(operator, "crystal/multiple", 14, "ritual_crystal", 0, 0);
        } else if (altar.getRitualCurrent().effect instanceof RitualSummoning) {
            boolean hostile = result.getType().getCategory() == MobCategory.MONSTER;
            work(operator, hostile ? "summon/hostile" : "summon/passive", hostile ? 14 : 11, "summoning", 0, 0);
        }
    }

    private static int crystalSpells(ItemStack stack) {
        if (!stack.hasTag()) return 0;
        int spells = 0;
        for (int slot = 1; slot <= 4; slot++) {
            var effect = ResourceLocation.tryParse(CrystalStaffItem.getEffect(stack, slot));
            if (effect != null && ComponentBaseRegistry.COMPONENTS.get().getValue(effect) != null) spells++;
        }
        return spells;
    }

    private static void ritual(Player player, RitualRecipe<?> recipe) {
        work(player, "ritual/completed", 12, "rituals", 2, 20);
        work(player, recipe.getId().getPath(), 10, "ritual_results", 0, 0);
        if (recipe.level > 0) work(player, "ritual/tier_" + recipe.level, recipe.level == 2 ? 16 : 10, "ritual_tier", 0, 0);
    }

    private static void discover(ServerPlayer player) {
        var profile = enrollment == null ? null : AuramAdapt.profile(player);
        if (profile == null) return;
        var data = profile.section(enrollment);
        if (data.assigned) return;
        var result = AuramSkills.assign(player, SKILL);
        if (result == AuramSkills.Change.CHANGED || result == AuramSkills.Change.UNCHANGED) {
            data.assigned = true;
            GameplaySkillXp.first(player, SKILL, "discovery", "druid", 10);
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
