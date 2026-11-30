package art.arcane.auram.compat.naturesaura;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.books.CarriedGuideOpened;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import de.ellpeck.naturesaura.blocks.ModBlocks;
import de.ellpeck.naturesaura.items.ItemAuraBottle;
import de.ellpeck.naturesaura.recipes.AltarRecipe;
import de.ellpeck.naturesaura.recipes.TreeRitualRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.Set;

public final class NaturistProgress {
    public static final String MOD = "naturesaura";
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "naturist");
    public static final ResourceLocation ICON = id("eye");
    private static final String DATA = "auram.naturist";
    private static final String OWNER = DATA + ".owner";
    private static final ResourceLocation GUIDE_ITEM = ResourceLocation.fromNamespaceAndPath("patchouli", "guide_book");
    private static final String GUIDE = "naturesaura:book";
    private static final Set<String> STARTER_ITEMS = Set.of("bottle_two_the_rebottling", "gold_fiber", "wood_stand",
            "aura_cache", "eye", "nature_altar", "offering_table");
    private static final Set<String> STARTER_ADVANCEMENTS = Set.of("get_book", "wood_stand", "eye", "infused_materials");
    private static final Set<String> OWNED_DEVICES = Set.of("wood_stand", "nature_altar", "offering_table",
            "flower_generator", "projectile_generator", "animal_spawner", "auto_crafter", "rf_converter", "field_creator");
    private static PlayerSection<Enrollment> enrollment;

    private NaturistProgress() {}

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Naturist", "Tend Aura, perform Forest rituals, and power natural devices.", ICON, 0xA9CF65);
        CarriedGuideOpened.listen(NaturistProgress::isGuide, NaturistProgress::readGuide);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(NaturistProgress::tick);
        bus.addListener(NaturistProgress::crafted);
        bus.addListener(EventPriority.LOWEST, NaturistProgress::placed);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("naturist_enrollment", Enrollment.class, Enrollment::new);
        NaturistAdaptations.register(registrar);
    }

    public static ResourceLocation id(String name) {
        return ResourceLocation.tryParse(name.contains(":") ? name : MOD + ":" + name);
    }

    public static boolean isGuide(ItemStack stack) {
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

    private static String nativeItem(ItemStack stack) {
        var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return MOD.equals(key.getNamespace()) ? key.getPath() : "";
    }

    private static boolean achieved(ServerPlayer player, String name) {
        var advancement = player.server.getAdvancements().getAdvancement(id(name));
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private static void readGuide(ServerPlayer player) {
        work(player, "book/held", 6, "reading", 0, 0);
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || enrollment == null || player.tickCount % 20 != 0 || !GameplaySkillXp.eligible(player)) return;
        var profile = AuramAdapt.profile(player);
        if (profile == null) return;
        var data = profile.section(enrollment);
        if (!data.checked) {
            data.checked = true;
            for (String starter : STARTER_ITEMS) {
                var item = BuiltInRegistries.ITEM.get(id(starter));
                if (player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0)
                    work(player, "craft/" + starter, 7, "crafting", 0, 0);
            }
            if (!has(player, "discovery") && STARTER_ADVANCEMENTS.stream().anyMatch(name -> achieved(player, name)))
                work(player, "book/arrived", 6, "reading", 0, 0);
        }
        if (!has(player, "discovery") && (isGuide(player.getMainHandItem()) || isGuide(player.getOffhandItem())))
            readGuide(player);
        if (!data.assigned && has(player, "discovery")) discover(player);
        if (data.assigned && !has(player, "environment/surplus") && achieved(player, "positive_imbalance"))
            work(player, "environment/surplus", 14, "environment", 0, 0);
    }

    private static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var stack = event.getCrafting();
        if (isGuide(stack)) {
            work(player, "book/crafted", 6, "reading", 0, 0);
            return;
        }
        String name = nativeItem(stack);
        if (!name.isEmpty()) work(player, "craft/" + name, 7, "crafting", 1, 14);
    }

    private static void placed(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)
                || !GameplaySkillXp.eligible(player)) return;
        if (event instanceof BlockEvent.EntityMultiPlaceEvent multi) {
            for (var snapshot : multi.getReplacedBlockSnapshots())
                bind(player, level.getBlockEntity(snapshot.getPos()));
        } else {
            bind(player, level.getBlockEntity(event.getPos()));
        }
    }

    private static void bind(ServerPlayer player, BlockEntity device) {
        if (device == null) return;
        var id = BuiltInRegistries.BLOCK.getKey(device.getBlockState().getBlock());
        if (!MOD.equals(id.getNamespace()) || !OWNED_DEVICES.contains(id.getPath())) return;
        var data = device.getPersistentData();
        if (!data.hasUUID(OWNER)) {
            data.putUUID(OWNER, player.getUUID());
            device.setChanged();
        }
    }

    public static ServerPlayer owner(BlockEntity device) {
        if (!(device.getLevel() instanceof ServerLevel level) || !device.getPersistentData().hasUUID(OWNER)) return null;
        var player = level.getServer().getPlayerList().getPlayer(device.getPersistentData().getUUID(OWNER));
        return player != null && player.serverLevel() == level && GameplaySkillXp.eligible(player) ? player : null;
    }

    public static void bottled(Player player, ItemStack output) {
        String name = nativeItem(output);
        if ("vacuum_bottle".equals(name)) {
            work(player, "bottle/vacuum", 12, "bottling", 1, 12);
        } else if ("aura_bottle".equals(name)) {
            var type = ItemAuraBottle.getType(output);
            if (type != null) work(player, "bottle/" + type.getName().getPath(), 10, "bottling", 1, 12);
        }
    }

    public static void ritual(BlockEntity stand, TreeRitualRecipe recipe, ItemStack result) {
        if (recipe == null || result.isEmpty()) return;
        var player = owner(stand);
        work(player, "ritual/completed", 13, "rituals", 2, 20);
        String name = nativeItem(result);
        if (!name.isEmpty()) work(player, "ritual/" + ("effect_powder".equals(name) ? "powder" : name), 10, "ritual_results", 0, 0);
    }

    public static void infusion(BlockEntity altar, AltarRecipe recipe, ItemStack output) {
        if (recipe == null || output.isEmpty()) return;
        var player = owner(altar);
        work(player, "infusion/completed", 13, "infusion", 2, 20);
        String name = nativeItem(output);
        if (!name.isEmpty()) work(player, "infusion/" + name, 10, "infusion_results", 0, 0);
        if (recipe.catalyst.test(new ItemStack(ModBlocks.CRUSHING_CATALYST)))
            work(player, "infusion/crushing", 11, "catalysts", 0, 0);
        if (recipe.catalyst.test(new ItemStack(ModBlocks.CONVERSION_CATALYST)))
            work(player, "infusion/conversion", 14, "catalysts", 0, 0);
    }

    public static void offering(BlockEntity table, ItemStack output) {
        if (output.isEmpty()) return;
        var player = owner(table);
        work(player, "offering/completed", 13, "offering", 2, 20);
        String name = nativeItem(output);
        switch (name) {
            case "sky_ingot" -> {
                work(player, "offering/sky", 15, "sky", 0, 0);
                if (output.getCount() >= 2) work(player, "offering/double", 14, "sky", 0, 0);
            }
            case "token_euphoria", "token_terror", "token_rage", "token_grief", "clock_hand" ->
                    work(player, "offering/" + name, 10, "offering_results", 0, 0);
        }
    }

    private static void discover(ServerPlayer player) {
        var profile = enrollment == null ? null : AuramAdapt.profile(player);
        if (profile == null) return;
        var data = profile.section(enrollment);
        if (data.assigned) return;
        var result = AuramSkills.assign(player, SKILL);
        if (result == AuramSkills.Change.CHANGED || result == AuramSkills.Change.UNCHANGED) {
            data.assigned = true;
            GameplaySkillXp.first(player, SKILL, "discovery", "naturist", 10);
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
