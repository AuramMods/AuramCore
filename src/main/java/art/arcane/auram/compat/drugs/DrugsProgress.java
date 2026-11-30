package art.arcane.auram.compat.drugs;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.books.CarriedGuideOpened;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import ivorius.psychedelicraft.block.entity.FluidMachineBlockEntity;
import ivorius.psychedelicraft.fluid.BrewProcess;
import ivorius.psychedelicraft.fluid.BrewProfile;
import ivorius.psychedelicraft.fluid.PSFluids;
import ivorius.psychedelicraft.item.PortableFluidItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.TradeWithVillagerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fluids.FluidStack;

import java.util.Set;

public final class DrugsProgress {
    public static final String MOD = "psychedelicraft";
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "drugs");
    public static final ResourceLocation ICON = id("distillery");
    private static final ResourceLocation GUIDE = ResourceLocation.fromNamespaceAndPath("patchouli", "guide_book");
    private static final String DATA = "auram.drugs";
    private static final String OPERATOR = DATA + ".operator";
    private static final String INPUT = DATA + ".input";
    private static final Set<String> STARTERS = Set.of("drying_table", "iron_drying_table", "mash_tub", "flask",
            "distillery", "lattice", "bottle_rack", "oak_barrel", "birch_barrel", "spruce_barrel", "jungle_barrel",
            "dark_oak_barrel", "acacia_barrel", "rift_jar", "stone_cup", "wooden_mug", "glass_chalice", "shot_glass",
            "bottle", "paper_bag", "obsidian_bottle");
    private static final Set<String> PREPARATIONS = Set.of("joint", "peyote_joint", "cigarette", "cigar", "smoking_pipe",
            "bong", "hash_muffin", "cocaine_powder", "lsd_square", "obsidian_dust");
    private static final Set<String> CROPS = Set.of("cannabis", "hop", "coffea", "coca", "tobacco", "tomatoes", "peyote",
            "jimsonweed", "belladonna", "morning_glory", "fruiting_juniper_leaves");
    private static final Set<String> HISTORIC = Set.of("wash_beer", "wash_grapes", "wash_sugar_cane",
            "drink_beer", "drink_mature_beer", "drink_wine", "drink_brandy", "drink_basi", "drink_rum");
    private static PlayerSection<Enrollment> enrollment;

    private DrugsProgress() {}

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Drugs",
                "Raise workshop crops, finish native batches, and study Reality Rifts.", ICON, 0xBF5475);
        CarriedGuideOpened.listen(DrugsProgress::guide, DrugsProgress::discover);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(DrugsProgress::crafted);
        bus.addListener(DrugsProgress::smelted);
        bus.addListener(DrugsProgress::traded);
        bus.addListener(DrugsProgress::tick);
        bus.addListener(EventPriority.LOWEST, DrugsProgress::harvested);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("drugs_enrollment", Enrollment.class, Enrollment::new);
        DrugsAdaptations.register(registrar);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.tryParse(path.contains(":") ? path : MOD + ":" + path);
    }

    public static boolean eligible(Player actor) {
        return actor instanceof ServerPlayer player && GameplaySkillXp.eligible(player);
    }

    public static void work(Player actor, String proof, int first, String activity, int repeat, int cap) {
        if (!eligible(actor)) return;
        ServerPlayer player = (ServerPlayer) actor;
        discover(player);
        boolean known = has(player, proof);
        if (!known) save(player, data -> data.putBoolean(proof, true));
        GameplaySkillXp.first(player, SKILL, proof, proof, first);
        if (known && repeat > 0) GameplaySkillXp.repeated(player, SKILL, activity, repeat, cap);
    }

    public static boolean has(ServerPlayer player, String proof) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(DATA).getBoolean(proof);
    }

    public static boolean qualifies(ServerPlayer player, String proof) {
        if (proof.startsWith("native/")) return nativeProof(player, proof.substring(7));
        if (proof.equals("process/fermented") && HISTORIC.stream()
                .filter(name -> name.equals("wash_beer") || name.equals("wash_sugar_cane"))
                .anyMatch(name -> nativeProof(player, name))) return true;
        if (!proof.startsWith("gear/")) return has(player, proof);
        ResourceLocation key = id(proof.substring(5));
        if (key == null) return false;
        var item = BuiltInRegistries.ITEM.get(key);
        return item != Items.AIR && (player.getOffhandItem().is(item) || player.getMainHandItem().is(item)
                || player.getInventory().items.stream().anyMatch(stack -> stack.is(item))
                || player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0);
    }

    private static void discover(ServerPlayer player) {
        if (!has(player, "discovery")) save(player, data -> data.putBoolean("discovery", true));
        var profile = enrollment == null ? null : AuramAdapt.profile(player);
        if (profile == null) return;
        var state = profile.section(enrollment);
        if (state.enrolled) return;
        var result = AuramSkills.assign(player, SKILL);
        if (result == AuramSkills.Change.CHANGED || result == AuramSkills.Change.UNCHANGED) {
            state.enrolled = true;
            GameplaySkillXp.first(player, SKILL, "discovery", "field_guide", 10);
            profile.requestSave();
        }
    }

    private static boolean guide(ItemStack stack) {
        return GUIDE.equals(BuiltInRegistries.ITEM.getKey(stack.getItem())) && stack.hasTag()
                && "psychedelicraft:psychedelicraft".equals(stack.getTag().getString("patchouli:book"));
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !eligible(event.player) || event.player.tickCount % 20 != 0
                || enrollment == null) return;
        ServerPlayer player = (ServerPlayer) event.player;
        var profile = AuramAdapt.profile(player);
        if (profile == null) return;
        var state = profile.section(enrollment);
        if (!state.checked) {
            state.checked = true;
            for (String starter : STARTERS) {
                var item = BuiltInRegistries.ITEM.get(id(starter));
                if (item != Items.AIR && player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0)
                    work(player, "make/" + starter, 7, "craft", 0, 0);
            }
            if (HISTORIC.stream().anyMatch(advancement -> nativeProof(player, advancement))) discover(player);
        }
        if (has(player, "discovery") || guide(player.getMainHandItem()) || guide(player.getOffhandItem())) discover(player);
    }

    private static boolean nativeProof(ServerPlayer player, String name) {
        var key = id(name);
        var advancement = key == null ? null : player.server.getAdvancements().getAdvancement(key);
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private static String nativeItem(ItemStack result) {
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(result.getItem());
        return MOD.equals(key.getNamespace()) ? key.getPath() : "";
    }

    private static void crafted(PlayerEvent.ItemCraftedEvent event) {
        ItemStack result = event.getCrafting();
        if (guide(result)) {
            work(event.getEntity(), "make/guide", 7, "craft", 0, 0);
            return;
        }
        String item = nativeItem(result);
        if (STARTERS.contains(item) || PREPARATIONS.contains(item))
            work(event.getEntity(), "make/" + item, 7, "craft", 1, 14);
        if (result.getItem() instanceof PortableFluidItem vessel && "stone_cup".equals(item)) {
            FluidStack fluid = vessel.contents(result);
            if (fluid.getFluid() == PSFluids.COFFEE.get()
                    && event.getInventory().countItem(BuiltInRegistries.ITEM.get(id("coffee_beans"))) >= 2)
                work(event.getEntity(), "coffee/cup", 9, "coffee", 1, 10);
        }
    }

    private static void smelted(PlayerEvent.ItemSmeltedEvent event) {
        ItemStack result = event.getSmelting();
        if ("coffee_beans".equals(nativeItem(result))) {
            work(event.getEntity(), "coffee/beans", 8, "coffee", 1, 10);
        } else if (result.getItem() instanceof PortableFluidItem vessel) {
            FluidStack fluid = vessel.contents(result);
            if (fluid.getFluid() == PSFluids.COFFEE.get() && BrewProfile.stage(fluid, "warmth", 2) == 2)
                work(event.getEntity(), "coffee/hot", 10, "coffee", 1, 10);
        }
    }

    private static void traded(TradeWithVillagerEvent event) {
        String result = nativeItem(event.getMerchantOffer().getResult());
        if (!result.isEmpty()) work(event.getEntity(), "trader/purchase", 10, "trade", 1, 12);
    }

    private static void harvested(BlockEvent.BreakEvent event) {
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(event.getState().getBlock());
        if (MOD.equals(key.getNamespace()) && CROPS.contains(key.getPath())
                && event.getPlayer().hasCorrectToolForDrops(event.getState())
                && event.getState().getValues().entrySet().stream().noneMatch(property ->
                        property.getKey().getName().equals("age") && Integer.valueOf(0).equals(property.getValue()))) {
            work(event.getPlayer(), "harvest/" + key.getPath(), 5, "harvest", 1, 12);
        }
    }

    public static void shear(ServerPlayer player) {
        work(player, "harvest/agave", 8, "harvest", 1, 12);
        int rate = DrugsAdaptations.benefit(player, DrugsAdaptations.Perk.SHEARING);
        if (rate <= 0) return;
        if (accrue(player, "shearing_credit", rate, 100) > 0) {
            ItemStack leaf = new ItemStack(BuiltInRegistries.ITEM.get(id("agave_leaf")));
            if (!player.getInventory().add(leaf)) player.drop(leaf, false);
        }
    }

    public static int dryingBonus(Player actor, int count) {
        int bonus = DrugsAdaptations.benefit(actor, DrugsAdaptations.Perk.DRYING);
        return bonus <= 0 ? 0 : accrue((ServerPlayer) actor, "drying_credit", count * bonus, 3);
    }

    private static int accrue(ServerPlayer player, String key, int credit, int threshold) {
        int balance = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG)
                .getCompound(DATA).getInt(key) + credit;
        save(player, data -> data.putInt(key, balance % threshold));
        return balance / threshold;
    }

    public static void dried(Player player, ItemStack result, int removed) {
        if (removed <= 0 || nativeItem(result).isEmpty()) return;
        work(player, "dry/finished", 10, "drying", 2, 16);
        work(player, "dry/" + nativeItem(result), 6, "drying", 0, 0);
    }

    public static void mash(BlockEntity tub, FluidStack finished) {
        if (finished.isEmpty()) return;
        Player owner = operator(tub);
        work(owner, "mash/finished", 10, "mash", 2, 16);
        work(owner, "mash/" + id(PSFluids.id(finished.getFluid())).getPath(), 6, "mash", 0, 0);
    }

    public static void processed(Player owner, BrewProcess process, FluidStack input) {
        switch (process) {
            case FERMENT -> {
                work(owner, "process/ferment", 10, "ferment", 1, 14);
                if (BrewProfile.stage(input, BrewProfile.FERMENTATION, 2) == 1)
                    work(owner, "process/fermented", 9, "ferment", 0, 0);
            }
            case MATURE -> {
                work(owner, "process/mature", 12, "mature", 1, 14);
                if (BrewProfile.stage(input, BrewProfile.MATURATION, 16) == 15)
                    work(owner, "process/matured", 14, "mature", 0, 0);
            }
            case DISTILL -> {
                work(owner, "process/distill", 12, "distill", 1, 14);
                if (PSFluids.isFlowerExtract(input.getFluid())) {
                    work(owner, "process/concentrate", 10, "distill", 0, 0);
                    if (BrewProfile.stage(input, BrewProfile.DISTILLATION, 2) == 1)
                        work(owner, "process/concentrate_twice", 10, "distill", 0, 0);
                } else {
                    work(owner, "process/spirit", 8, "distill", 0, 0);
                }
            }
            case ACETIFY -> work(owner, "process/vinegar", 8, "ferment", 0, 0);
            case HARDEN -> work(owner, "process/slurry", 9, "slurry", 1, 8);
            default -> { }
        }
    }

    public static int duration(BlockEntity machine, BrewProcess process, int nativeTicks) {
        DrugsAdaptations.Perk perk = switch (process) {
            case FERMENT -> DrugsAdaptations.Perk.FERMENT;
            case MATURE -> DrugsAdaptations.Perk.MATURE;
            case DISTILL -> DrugsAdaptations.Perk.DISTILL;
            default -> null;
        };
        int reduction = perk == null ? 0 : DrugsAdaptations.benefit(operator(machine), perk);
        return reduction == 0 ? nativeTicks : Math.max(1, (int) ((nativeTicks * (100L - reduction) + 99) / 100));
    }

    public static void served(Player player, FluidStack drink) {
        if (drink.isEmpty() || PSFluids.brew(drink.getFluid()) == null && drink.getFluid() != PSFluids.COFFEE.get()) return;
        work(player, "serve/" + id(PSFluids.id(drink.getFluid())).getPath(), 8, "serving", 1, 10);
    }

    public static void captured(ServerPlayer player, float amount) {
        if (amount <= 0 || has(player, "rift/reserve")) return;
        if (!has(player, "rift/capture")) work(player, "rift/capture", 14, "rift", 0, 0);
        float total = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(DATA)
                .getFloat("rift_capture") + amount;
        if (total >= 0.05F) {
            work(player, "rift/reserve", 20, "rift", 0, 0);
            save(player, data -> data.remove("rift_capture"));
        } else {
            save(player, data -> data.putFloat("rift_capture", total));
        }
    }

    public static ServerPlayer operator(BlockEntity machine) {
        return owner(machine, OPERATOR);
    }

    public static void operator(BlockEntity machine, Player actor) {
        setOwner(machine, OPERATOR, actor);
    }

    public static void menuInput(BlockEntity machine, Player actor) {
        setOwner(machine, INPUT, actor);
    }

    public static ServerPlayer menuInput(BlockEntity machine) {
        return owner(machine, INPUT);
    }

    private static ServerPlayer owner(BlockEntity machine, String key) {
        if (!(machine.getLevel() instanceof ServerLevel level) || !machine.getPersistentData().hasUUID(key)) return null;
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(machine.getPersistentData().getUUID(key));
        return player != null && player.serverLevel() == level && eligible(player) ? player : null;
    }

    private static void setOwner(BlockEntity machine, String key, Player actor) {
        if (!(machine.getLevel() instanceof ServerLevel)) return;
        CompoundTag data = machine.getPersistentData();
        if (eligible(actor)) {
            if (data.hasUUID(key) && data.getUUID(key).equals(actor.getUUID())) return;
            data.putUUID(key, actor.getUUID());
        } else {
            if (!data.contains(key)) return;
            data.remove(key);
        }
        machine.setChanged();
    }

    public static Runnable observeMenu(AbstractContainerMenu menu, ServerPlayer player, net.minecraft.core.BlockPos position) {
        if (!(player.level().getBlockEntity(position) instanceof FluidMachineBlockEntity machine)
                || !eligible(player) || !menu.stillValid(player)) return null;
        ItemStack before = machine.getItem(FluidMachineBlockEntity.INPUT).copy();
        return () -> {
            ItemStack after = machine.getItem(FluidMachineBlockEntity.INPUT);
            if (!after.isEmpty() && !ItemStack.matches(before, after)) menuInput(machine, player);
        };
    }

    private static void save(ServerPlayer player, java.util.function.Consumer<CompoundTag> change) {
        var root = player.getPersistentData();
        var persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        var progress = persisted.getCompound(DATA);
        change.accept(progress);
        persisted.put(DATA, progress);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    private static final class Enrollment {
        private boolean enrolled;
        private transient boolean checked;
    }
}
