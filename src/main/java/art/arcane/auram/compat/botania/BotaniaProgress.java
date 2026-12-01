package art.arcane.auram.compat.botania;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.books.CarriedGuideOpened;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.player.AdvancementEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import vazkii.botania.common.item.BotaniaItems;

import java.util.List;
import java.util.Set;

public final class BotaniaProgress {
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "elven");
    private static final String DATA_KEY = "auram.botania";
    private static final List<TagKey<Item>> DISCOVERY_PLANTS = List.of(
            ItemTags.create(id("mystical_flowers")),
            ItemTags.create(id("double_mystical_flowers")),
            ItemTags.create(id("shimmering_mushrooms")),
            ItemTags.create(id("special_flowers")),
            ItemTags.create(id("floating_flowers")),
            ItemTags.create(id("mini_flowers")));
    private static final Set<ResourceLocation> DISCOVERY_ADVANCEMENTS = Set.of(
            id("main/flower_pickup"), id("main/lexicon_use"), id("main/elf_lexicon_pickup"),
            id("main/elf_portal_open"), id("main/gaia_guardian_kill"), id("challenge/gaia_guardian_hardmode"));
    private static PlayerSection<Enrollment> enrollment;

    private BotaniaProgress() {}

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Elven",
                "Tend living flowers, channel mana and deepen your craft in Botania.",
                id("lexicon"), 0x549C5C);
        BotaniaGameplayXp.install();
        CarriedGuideOpened.listen(stack -> stack.is(BotaniaItems.lexicon), BotaniaProgress::discover);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(BotaniaProgress::onPickup);
        bus.addListener(BotaniaProgress::onEquipmentChanged);
        bus.addListener(BotaniaProgress::onLogin);
        bus.addListener(BotaniaProgress::onPlayerTick);
        bus.addListener(BotaniaProgress::onAdvancement);
        bus.addListener(BotaniaAdaptations::onHurt);
        bus.addListener(BotaniaAdaptations::onFall);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("botania_enrollment", Enrollment.class, Enrollment::new);
        BotaniaAdaptations.register(registrar);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("botania", path);
    }

    static boolean eligible(ServerPlayer player) {
        return player != null && !(player instanceof FakePlayer) && !player.isSpectator();
    }

    static boolean advancement(ServerPlayer player, String path) {
        var id = ResourceLocation.tryBuild("botania", path);
        return id != null && advancement(player, id);
    }

    private static boolean advancement(ServerPlayer player, ResourceLocation id) {
        var advancement = player.server.getAdvancements().getAdvancement(id);
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    static boolean hasOpenedAlfheim(ServerPlayer player) {
        return flag(player, "alfheim_opened") || advancement(player, "main/elf_lexicon_pickup");
    }

    public static void alfheimOpened(ServerPlayer player) {
        if (!eligible(player)) return;
        mark(player, "alfheim_opened");
        discover(player);
        BotaniaGameplayXp.openedAlfheim(player);
    }

    static boolean discovered(ServerPlayer player) {
        return eligible(player) && flag(player, "discovered");
    }

    private static boolean discoveryItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(BotaniaItems.lexicon)) return true;
        for (var tag : DISCOVERY_PLANTS) {
            if (stack.is(tag)) return true;
        }
        return false;
    }

    private static void onPickup(PlayerEvent.ItemPickupEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !discovered(player)
                && discoveryItem(event.getStack())) discover(player);
    }

    private static void onEquipmentChanged(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !discovered(player)
                && event.getTo().is(BotaniaItems.lexicon)) discover(player);
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && eligible(player)) refreshDiscovery(player);
    }

    private static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || !eligible(player)) return;
        if (player.tickCount % 40 == 0) refreshDiscovery(player);
        if (player.isShiftKeyDown() && player.tickCount % 20 == 0) BotaniaAdaptations.inspectPool(player);
    }

    private static void refreshDiscovery(ServerPlayer player) {
        if (!discovered(player)) {
            var inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                if (discoveryItem(inventory.getItem(slot))) {
                    discover(player);
                    return;
                }
            }
            for (var advancement : DISCOVERY_ADVANCEMENTS) {
                if (advancement(player, advancement)) {
                    discover(player);
                    return;
                }
            }
        } else {
            enroll(player);
        }
    }

    private static void onAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !discovered(player)
                && DISCOVERY_ADVANCEMENTS.contains(event.getAdvancement().getId())) discover(player);
    }

    private static void discover(ServerPlayer player) {
        if (!eligible(player)) return;
        mark(player, "discovered");
        enroll(player);
    }

    private static void enroll(ServerPlayer player) {
        var profile = AuramAdapt.profile(player);
        if (profile == null || enrollment == null) return;
        var state = profile.section(enrollment);
        if (state.processed) return;
        var result = AuramSkills.assign(player, SKILL);
        if (result == AuramSkills.Change.CHANGED || result == AuramSkills.Change.UNCHANGED) {
            state.processed = true;
            profile.requestSave();
        }
    }

    static boolean flag(ServerPlayer player, String key) {
        return data(player).getBoolean(key);
    }

    public static boolean hasCraftedRune(ServerPlayer player) {
        return flag(player, "rune_craft");
    }

    static void mark(ServerPlayer player, String key) {
        if (flag(player, key)) return;
        var data = data(player);
        data.putBoolean(key, true);
        save(player, data);
    }

    static boolean countCraft(ServerPlayer player, String key, int needed) {
        var data = data(player);
        int crafts = Math.min(data.getInt(key), needed - 1) + 2;
        data.putInt(key, crafts % needed);
        save(player, data);
        return crafts >= needed;
    }

    private static CompoundTag data(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(DATA_KEY);
    }

    private static void save(ServerPlayer player, CompoundTag data) {
        var root = player.getPersistentData();
        var persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        persisted.put(DATA_KEY, data);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    public static final class Enrollment {
        private boolean processed;
    }
}
