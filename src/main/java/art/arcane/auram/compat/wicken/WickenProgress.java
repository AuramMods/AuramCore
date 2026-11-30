package art.arcane.auram.compat.wicken;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.books.CarriedGuideOpened;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import java.util.Set;

public final class WickenProgress {
    public static final String MOD = "hexerei";
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "wicken");
    public static final ResourceLocation ICON = id("book_of_shadows");
    private static final String HISTORY = "auram.wicken";
    private static final Set<String> STARTERS = Set.of("mixing_cauldron", "herb_drying_rack", "willow_drying_rack",
            "mahogany_drying_rack", "witch_hazel_drying_rack", "book_of_shadows_altar", "mahogany_woodcutter",
            "willow_woodcutter", "witch_hazel_woodcutter");
    private static PlayerSection<Enrollment> enrollment;

    private WickenProgress() {}

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Wicken",
                "Practice witchcraft, tend familiars, and master Hexerei's workshop and broom flight.", ICON, 0xB894E1);
        CarriedGuideOpened.listen(WickenProgress::isGuide, WickenProgress::readGuide);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(WickenProgress::crafted);
        bus.addListener(WickenProgress::tick);
        bus.addListener(WickenProgress::interactWithFamiliar);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("wicken_enrollment", Enrollment.class, Enrollment::new);
        WickenAdaptations.register(registrar);
    }

    public static ResourceLocation id(String value) {
        return value.indexOf(':') >= 0 ? ResourceLocation.tryParse(value) : ResourceLocation.tryBuild(MOD, value);
    }

    public static boolean isGuide(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(ICON);
    }

    public static void work(Player actor, String proof, int first, String category, int repeat, int cap) {
        if (!(actor instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        discover(player);
        boolean known = has(player, proof);
        remember(player, proof);
        GameplaySkillXp.first(player, SKILL, proof, proof, first);
        if (known && repeat > 0) GameplaySkillXp.repeated(player, SKILL, category, repeat, cap);
    }

    public static void product(Player player, String station, ItemStack result, int first) {
        if (result.isEmpty()) return;
        var item = BuiltInRegistries.ITEM.getKey(result.getItem());
        work(player, station + "/" + item, first, station, 1, 20);
    }

    public static void familiar(ServerPlayer player, TamableAnimal animal) {
        if (!animal.isTame() || !animal.isOwnedBy(player)) return;
        var type = BuiltInRegistries.ENTITY_TYPE.getKey(animal.getType());
        if (MOD.equals(type.getNamespace()) && ("crow".equals(type.getPath()) || "owl".equals(type.getPath()))) {
            work(player, "familiar/" + type.getPath(), 14, "familiar", 0, 0);
        }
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
                || player.getInventory().items.stream().anyMatch(stack -> stack.is(item)));
    }

    private static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var item = BuiltInRegistries.ITEM.getKey(event.getCrafting().getItem());
        if (!MOD.equals(item.getNamespace())) return;
        boolean starter = STARTERS.contains(item.getPath());
        if (starter || has(player, "discovery")) work(player, "make/" + item, starter ? 9 : 5, "craft", 1, 20);
    }

    private static void interactWithFamiliar(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTarget() instanceof TamableAnimal animal) {
            familiar(player, animal);
        }
    }

    private static void readGuide(ServerPlayer player) {
        work(player, "guide/held", 6, "guide", 0, 0);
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
                var result = id(starter);
                var item = BuiltInRegistries.ITEM.get(result);
                if (player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0) {
                    work(player, "make/" + result, 9, "craft", 0, 0);
                }
            }
        }
        if (!has(player, "guide/held") && (isGuide(player.getMainHandItem()) || isGuide(player.getOffhandItem()))) {
            readGuide(player);
        } else if (has(player, "discovery")) {
            discover(player);
        }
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
            GameplaySkillXp.first(player, SKILL, "discovery", "hexerei_fieldwork", 10);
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
