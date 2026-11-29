package art.arcane.auram.compat.trinkster;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import com.mcjty.fancytrinkets.datapack.CustomRegistries;
import com.mcjty.fancytrinkets.setup.Registration;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.event.CurioChangeEvent;

public final class TrinksterProgress {
    public static final String MOD = "fancytrinkets";
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "trinkster");
    public static final ResourceLocation ICON = id("experience_crafter");
    private static final String HISTORY = "auram.trinkster";
    private static PlayerSection<Enrollment> enrollment;

    private TrinksterProgress() {}

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Trinkster",
                "Gather essence, craft and reforge Fancy Trinkets, and use their Curios abilities.", ICON, 0xE6BD67);
        MinecraftForge.EVENT_BUS.addListener(TrinksterProgress::crafted);
        MinecraftForge.EVENT_BUS.addListener(TrinksterProgress::changedCurio);
        MinecraftForge.EVENT_BUS.addListener(TrinksterProgress::tick);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("trinkster_enrollment", Enrollment.class, Enrollment::new);
        TrinksterAdaptations.register(registrar);
    }

    public static ResourceLocation id(String value) {
        return value.indexOf(':') >= 0 ? ResourceLocation.tryParse(value) : ResourceLocation.tryBuild(MOD, value);
    }

    public static ResourceLocation variant(Level level, ItemStack stack) {
        if (stack.isEmpty() || stack.getTag() == null) return null;
        var id = ResourceLocation.tryParse(stack.getTag().getString("id"));
        if (id == null || !MOD.equals(id.getNamespace()) || !stack.getCapability(Registration.TRINKET_ITEM_CAPABILITY).isPresent()) return null;
        var definition = level.registryAccess().registryOrThrow(CustomRegistries.TRINKET_REGISTRY_KEY).get(id);
        return definition != null && definition.item().equals(BuiltInRegistries.ITEM.getKey(stack.getItem())) ? id : null;
    }

    public static boolean equipped(ServerPlayer player, String name) {
        var expected = id(name);
        return CuriosApi.getCuriosInventory(player)
                .map(handler -> handler.findFirstCurio(stack -> expected.equals(variant(player.level(), stack))).isPresent())
                .orElse(false);
    }

    private static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ICON.equals(BuiltInRegistries.ITEM.getKey(event.getCrafting().getItem()))) {
            work(player, "bench", 10, "building", 0, 0);
        }
    }

    private static void changedCurio(CurioChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && GameplaySkillXp.eligible(player)) noteWearer(player, event.getTo());
    }

    private static void noteWearer(ServerPlayer player, ItemStack stack) {
        var id = variant(player.level(), stack);
        if (id != null && !has(player, "equip/" + id.getPath())) {
            work(player, "equip/" + id.getPath(), 10, "accessories", 0, 0);
        }
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 20 != 0 || !GameplaySkillXp.eligible(player) || enrollment == null) return;
        var profile = AuramAdapt.profile(player);
        if (profile == null) return;
        var state = profile.section(enrollment);
        if (state.checked) {
            if (has(player, "discovery")) discover(player);
            return;
        }
        state.checked = true;
        if (everCraftedBench(player)) work(player, "bench", 10, "building", 0, 0);
        CuriosApi.getCuriosInventory(player).ifPresent(handler -> {
            var equipped = handler.getEquippedCurios();
            for (int slot = 0; slot < equipped.getSlots(); slot++) noteWearer(player, equipped.getStackInSlot(slot));
        });
        if (has(player, "discovery")) discover(player);
    }

    private static boolean everCraftedBench(ServerPlayer player) {
        var bench = BuiltInRegistries.ITEM.get(ICON);
        return player.getStats().getValue(Stats.ITEM_CRAFTED.get(bench)) > 0;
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
        if (key.startsWith("variant/")) {
            String path = key.substring(8);
            var wanted = id(path);
            return wanted != null && (has(player, "equip/" + path) || has(player, "craft/" + path)
                    || wanted.equals(variant(player.level(), player.getOffhandItem()))
                    || player.getInventory().items.stream().anyMatch(stack -> wanted.equals(variant(player.level(), stack))));
        }
        return has(player, key);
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
            GameplaySkillXp.first(player, SKILL, "discovery", "fancy_trinkets_fieldwork", 10);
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
