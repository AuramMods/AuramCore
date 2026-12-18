package art.arcane.auram;

import art.arcane.auram.join.JoinSnapshotNetwork;
import art.arcane.auram.join.QuestDefinitionNetwork;
import art.arcane.auram.join.RecipeReloadNetwork;
import art.arcane.auram.books.BookNetwork;
import art.arcane.auram.books.BookLibraryNetwork;
import art.arcane.auram.origin.AristocratManorLoot;
import art.arcane.auram.origin.CloudCitadelLoot;
import art.arcane.auram.origin.KitchenSinkCastleLoot;
import art.arcane.auram.origin.OriginQuests;
import art.arcane.auram.origin.OriginNetwork;
import art.arcane.auram.origin.OriginResetNetwork;
import art.arcane.auram.combat.MissedSwingNetwork;
import art.arcane.auram.commands.AuramCommands;
import art.arcane.auram.compat.adapt.AdaptKnowledgeNetwork;
import art.arcane.auram.compat.adapt.InsightFocusNetwork;
import art.arcane.auram.compat.adapt.AdaptLegacyPlayerData;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.dimensions.DimensionJournalNetwork;
import art.arcane.auram.compat.dimensions.DimensionMilestoneTask;
import art.arcane.auram.compat.dimensions.DimensionProgress;
import art.arcane.auram.compat.quests.AdaptQuestTypes;
import art.arcane.auram.compat.astral.AstralMilestoneTask;
import art.arcane.auram.compat.astral.AstralProgress;
import art.arcane.auram.compat.embers.EmbersMilestoneTask;
import art.arcane.auram.compat.embers.EmbersProgress;
import art.arcane.auram.compat.malum.MalumMilestoneTask;
import art.arcane.auram.compat.malum.MalumProgress;
import art.arcane.auram.compat.ars.ArsMilestoneTask;
import art.arcane.auram.compat.enderio.EnderMilestoneTask;
import art.arcane.auram.compat.enderio.EnderProgress;
import art.arcane.auram.compat.arcanearchives.ArchiveMilestoneTask;
import art.arcane.auram.compat.arcanearchives.ArchiveProgress;
import art.arcane.auram.compat.imperium.AlterationMilestoneTask;
import art.arcane.auram.compat.imperium.AlterationProgress;
import art.arcane.auram.compat.arsnouveau.NouveauMilestoneTask;
import art.arcane.auram.compat.arsnouveau.NouveauProgress;
import art.arcane.auram.compat.mekanism.MekanistMilestoneTask;
import art.arcane.auram.compat.mekanism.MekanistProgress;
import art.arcane.auram.compat.forging.ForgingMilestoneTask;
import art.arcane.auram.compat.forging.ForgingProgress;
import art.arcane.auram.compat.accounting.AccountingMilestoneTask;
import art.arcane.auram.compat.accounting.AccountingProgress;
import art.arcane.auram.compat.apotheology.ApotheologyMilestoneTask;
import art.arcane.auram.compat.apotheology.ApotheologyProgress;
import art.arcane.auram.compat.industrialforegoing.progression.IndustrialistMilestoneTask;
import art.arcane.auram.compat.industrialforegoing.progression.IndustrialistProgress;
import art.arcane.auram.compat.bewitchment.progression.WickedMilestoneTask;
import art.arcane.auram.compat.draconicevolution.DraconicMilestoneTask;
import art.arcane.auram.compat.butchery.ButcherMilestoneTask;
import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import art.arcane.auram.compat.draconicevolution.DraconicProgress;
import art.arcane.auram.compat.butchery.ButcherProgress;
import art.arcane.auram.compat.projectred.ElectricianMilestoneTask;
import art.arcane.auram.compat.projectred.ElectricianProgress;
import art.arcane.auram.compat.mysticism.MysticismMilestoneTask;
import art.arcane.auram.compat.mysticism.MysticismProgress;
import art.arcane.auram.compat.psionic.PsionicMilestoneTask;
import art.arcane.auram.compat.psionic.PsionicProgress;
import art.arcane.auram.compat.integrator.IntegratorMilestoneTask;
import art.arcane.auram.compat.integrator.IntegratorProgress;
import art.arcane.auram.compat.pneumatics.PneumaticsMilestoneTask;
import art.arcane.auram.compat.pneumatics.PneumaticsProgress;
import art.arcane.auram.compat.nuclear.NuclearMilestoneTask;
import art.arcane.auram.compat.nuclear.NuclearProgress;
import art.arcane.auram.compat.storagous.StoragousMilestoneTask;
import art.arcane.auram.compat.storagous.StoragousProgress;
import art.arcane.auram.compat.wicken.WickenMilestoneTask;
import art.arcane.auram.compat.wicken.WickenProgress;
import art.arcane.auram.compat.networking.NetworkingMilestoneTask;
import art.arcane.auram.compat.networking.NetworkingProgress;
import art.arcane.auram.compat.arcane.ArcaneMilestoneTask;
import art.arcane.auram.compat.arcane.ArcaneProgress;
import art.arcane.auram.compat.engineer.EngineerMilestoneTask;
import art.arcane.auram.compat.engineer.EngineerProgress;
import art.arcane.auram.compat.quantum.QuantumMilestoneTask;
import art.arcane.auram.compat.quantum.QuantumProgress;
import art.arcane.auram.compat.drugs.DrugsProgress;
import art.arcane.auram.compat.nomadictents.NomadicProgress;
import art.arcane.auram.compat.occultism.OccultProgress;
import art.arcane.auram.compat.projecte.EquivalenceMilestoneTask;
import art.arcane.auram.compat.projecte.EquivalenceProgress;
import art.arcane.auram.compat.satiscraftory.OptimizationMilestoneTask;
import art.arcane.auram.compat.satiscraftory.OptimizationProgress;
import art.arcane.auram.compat.aquaculture.FishingProgress;
import art.arcane.auram.compat.naturesaura.NaturistProgress;
import art.arcane.auram.compat.extremereactors.ExtremismMilestoneTask;
import art.arcane.auram.compat.extremereactors.ExtremismProgress;
import art.arcane.auram.compat.terramity.AdventuringMilestoneTask;
import art.arcane.auram.compat.terramity.AdventuringProgress;
import art.arcane.auram.compat.theurgy.TheurgyMilestoneTask;
import art.arcane.auram.compat.theurgy.TheurgyProgress;
import art.arcane.auram.compat.witchery.WitcheryMilestoneTask;
import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.auram.compat.thermal.ThermodynamicsMilestoneTask;
import art.arcane.auram.compat.thermal.ThermodynamicsProgress;
import art.arcane.auram.compat.rootsclassic.DruidProgress;
import art.arcane.auram.compat.rootsclassic.DruidMilestoneTask;
import art.arcane.auram.compat.naturesaura.NaturistMilestoneTask;
import art.arcane.auram.compat.aquaculture.FishingMilestoneTask;
import art.arcane.auram.compat.occultism.OccultMilestoneTask;
import art.arcane.auram.compat.nomadictents.NomadicMilestoneTask;
import art.arcane.auram.compat.drugs.DrugsMilestoneTask;
import art.arcane.auram.compat.chef.ChefMilestoneTask;
import art.arcane.auram.compat.chef.ChefProgress;
import art.arcane.auram.compat.trinkster.TrinksterMilestoneTask;
import art.arcane.auram.compat.trinkster.TrinksterProgress;
import art.arcane.auram.compat.create.progression.CreationistMilestoneTask;
import art.arcane.auram.compat.create.progression.CreationistProgress;
import art.arcane.auram.compat.ars.ArsProgress;
import art.arcane.auram.compat.bloodmagic.BloodMagicMilestoneTask;
import art.arcane.auram.compat.bloodmagic.BloodMagicProgress;
import art.arcane.auram.compat.botania.BotaniaMilestoneTask;
import art.arcane.auram.compat.botania.BotaniaProgress;
import art.arcane.auram.compat.thaumcraft.ThaumcraftProgress;
import art.arcane.auram.compat.thaumcraft.ThaumcraftAspectReward;
import art.arcane.auram.compat.thaumcraft.ThaumcraftResearchTask;
import art.arcane.auram.enchantment.ChiselEnchantment;
import art.arcane.auram.item.*;
import art.arcane.auram.field.FieldCoordinates;
import art.arcane.auram.weather.WeatherConfig;
import art.arcane.auram.light.LightInterop;
import art.arcane.auram.loot.RockLootModifier;
import art.arcane.auram.map.SurfaceMapNetwork;
import art.arcane.auram.waystone.DestinationMapNetwork;
import art.arcane.auram.tweak.LogRetention;
import art.arcane.auram.tweak.NightConfigWatchers;
import art.arcane.auram.util.RecipeCache;
import art.arcane.auram.vapor.VaporInterop;
import art.arcane.auram.wind.WindInterop;
import art.arcane.auram.rf.RfInterop;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.*;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Mod(Auram.MODID)
public class Auram {
    public static final String MODID = "auram";
    private static final Logger LOGGER = LogUtils.getLogger();
    public static boolean BYPASS_ROCK_GENERATION = false;
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    public static final DeferredRegister<Enchantment> ENCHANTMENTS = DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    public static final DeferredRegister<Codec<? extends IGlobalLootModifier>> LOOT_MODIFIERS = DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, MODID);
    public static final RegistryObject<Item> ROCK = ITEMS.register("rock", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> BUNDLED_STICKS = ITEMS.register("bundled_sticks", BundledSticks::new);
    public static final RegistryObject<Item> JOURNEY_MAP = ITEMS.register("journey_map", JourneyMap::new);
    public static final RegistryObject<Item> CREATE_INSPIRATION_BOOK = ITEMS.register("create_inspiration_book", CreateInspirationBook::new);
    public static final RegistryObject<Item> ENDER_JADE = ITEMS.register("ender_jade", EnderJade::new);
    public static final RegistryObject<Item> ROCK_CRATE = ITEMS.register("rock_catalyst", RockCatalyst::new);
    public static final RegistryObject<Item> GEAR = ITEMS.register("gear", GearItem::new);
    public static final RegistryObject<Item> PLATE = ITEMS.register("plate", PlateItem::new);
    @SuppressWarnings("rawtypes")
    public static final RegistryObject[] COMPONENTS = new RegistryObject[]{GEAR, PLATE};
    public static final RegistryObject<Codec<RockLootModifier>> ROCK_MODIFIER = LOOT_MODIFIERS.register("rock_drops", RockLootModifier.CODEC);
    public static final RegistryObject<Codec<AristocratManorLoot>> MANOR_LOOT =
            LOOT_MODIFIERS.register("aristocrat_manor", AristocratManorLoot.CODEC);
    public static final RegistryObject<Codec<KitchenSinkCastleLoot>> CASTLE_LOOT =
            LOOT_MODIFIERS.register("kitchen_sink_castle", KitchenSinkCastleLoot.CODEC);
    public static final RegistryObject<Codec<CloudCitadelLoot>> CITADEL_LOOT =
            LOOT_MODIFIERS.register("cloud_citadel", CloudCitadelLoot.CODEC);
    public static final Map<Item, Block> ROCK_ITEM_TO_ORE_BLOCK = new HashMap<>();
    public static final Map<ResourceLocation, ResourceLocation> ORE_BLOCK_ID_TO_ROCK_ID = new HashMap<>();
    public static final List<ResourceLocation> GENERATED_ROCKS = new ArrayList<>();
    public static final RegistryObject<Enchantment> CHISEL = ENCHANTMENTS.register("chisel", ChiselEnchantment::new);
    
    public static final RegistryObject<CreativeModeTab> AURAM_TAB = CREATIVE_TABS.register("auram_tab", () -> CreativeModeTab.builder()
            .title(Component.literal("Auram"))
            .icon(() -> new ItemStack(ENDER_JADE.get()))
            .displayItems((params, output) -> {
                output.accept(Auram.ENDER_JADE.get());
                output.accept(Auram.JOURNEY_MAP.get());
                output.accept(Auram.BUNDLED_STICKS.get());
                output.accept(Auram.ROCK_CRATE.get());
                
                for (Item item : ForgeRegistries.ITEMS) {
                    ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
                    if (key != null && key.getNamespace().equals(MODID)) {
                        output.accept(item);
                    }
                }
            })
            .build());


    public Auram(FMLJavaModLoadingContext context) {
        IEventBus modEventBus = context.getModEventBus();
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        ENCHANTMENTS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        CREATIVE_TABS.register(modEventBus);
        LOOT_MODIFIERS.register(modEventBus);
        RecipeCache.load();
        modEventBus.register(this);
        modEventBus.addListener(this::onCommonSetup);
        modEventBus.addListener(NightConfigWatchers::onLoadComplete);
        modEventBus.addListener(art.arcane.auram.util.WorldgenToggles::onConfig);
        modEventBus.addListener(art.arcane.auram.map.DimensionMapPolicy::onConfig);
        context.registerConfig(ModConfig.Type.COMMON, AuramConfig.COMMON_SPEC);
        WeatherConfig.registerServer(context, AuramConfig.SERVER.weather, AuramConfig.SERVER_SPEC, "auram-server.toml");
        modEventBus.addListener(VaporInterop::connect);
        modEventBus.addListener(WindInterop::connect);
        modEventBus.addListener(LightInterop::connect);
        modEventBus.addListener(RfInterop::connect);
        modEventBus.addListener(FieldCoordinates::connect);
        JoinSnapshotNetwork.register();
        if (ModList.get().isLoaded("ftbquests")) QuestDefinitionNetwork.register();
        RecipeReloadNetwork.register();
        SurfaceMapNetwork.register();
        DestinationMapNetwork.register();
        BookNetwork.register();
        BookLibraryNetwork.register();
        OriginNetwork.register();
        OriginResetNetwork.register();
        MissedSwingNetwork.register();
        DimensionJournalNetwork.register();
        AdaptKnowledgeNetwork.register();
        art.arcane.auram.emc.projecte.EmcEconomyNetwork.register();
        InsightFocusNetwork.register();
        MinecraftForge.EVENT_BUS.register(new AuramCommands());
        MinecraftForge.EVENT_BUS.register(new art.arcane.auram.emc.EmcCommands());
        MinecraftForge.EVENT_BUS.register(new art.arcane.auram.emc.extract.EmcCensus.Ticker());
        MinecraftForge.EVENT_BUS.register(new art.arcane.auram.emc.projecte.EmcEconomyNetwork.Listener());
        MinecraftForge.EVENT_BUS.register(new art.arcane.auram.emc.EmcProbe.Ticker());
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.server.ServerStoppedEvent event) -> {
            art.arcane.auram.util.TerrainNoisePool.invalidate();
            art.arcane.auram.util.ChunkNoisePool.invalidate();
        });
    } 

    private void onCommonSetup(FMLCommonSetupEvent event) {
        LogRetention.onStartup();
        if (ModList.get().isLoaded("adapt")) {
            event.enqueueWork(() -> {
                boolean questsLoaded = ModList.get().isLoaded("ftbquests");
                DimensionProgress.install();
                boolean thaumaturgeLoaded = ModList.get().isLoaded("thaumaturge");
                if (thaumaturgeLoaded) ThaumcraftProgress.install();
                boolean astralLoaded = ModList.get().isLoaded("astralsorcery");
                if (astralLoaded) AstralProgress.install();
                boolean botaniaLoaded = ModList.get().isLoaded("botania");
                if (botaniaLoaded) BotaniaProgress.install();
                boolean bloodMagicLoaded = ModList.get().isLoaded("bloodmagic");
                if (bloodMagicLoaded) BloodMagicProgress.install();
                boolean embersLoaded = ModList.get().isLoaded("embers");
                if (embersLoaded) EmbersProgress.install();
                boolean malumLoaded = ModList.get().isLoaded("malum");
                if (malumLoaded) MalumProgress.install();
                boolean arsLoaded = ModList.get().isLoaded("arsmagicalegacy");
                if (arsLoaded) ArsProgress.install();
                boolean enderIoLoaded = ModList.get().isLoaded("enderio");
                if (enderIoLoaded) {
                    EnderProgress.install();
                    RfInterop.setEnderObserver(EnderProgress::observeRoute);
                }
                boolean archiveLoaded = ModList.get().isLoaded("arcanearchives");
                if (archiveLoaded) ArchiveProgress.install();
                boolean imperiumLoaded = ModList.get().isLoaded("imperium");
                if (imperiumLoaded) AlterationProgress.install();
                boolean nouveauLoaded = ModList.get().isLoaded("ars_nouveau");
                if (nouveauLoaded) NouveauProgress.install();
                boolean mekanismLoaded = ModList.get().isLoaded("mekanism");
                if (mekanismLoaded) MekanistProgress.install();
                boolean tinkersLoaded = ModList.get().isLoaded("tconstruct");
                if (tinkersLoaded) ForgingProgress.install();
                boolean tomsLoaded = ModList.get().isLoaded("toms_storage");
                if (tomsLoaded) AccountingProgress.install();
                boolean apotheosisLoaded = ModList.get().isLoaded("apotheosis");
                if (apotheosisLoaded) ApotheologyProgress.install();
                boolean industrialForegoingLoaded = ModList.get().isLoaded("industrialforegoing");
                if (industrialForegoingLoaded) IndustrialistProgress.install();
                boolean createLoaded = ModList.get().isLoaded("create");
                if (createLoaded) CreationistProgress.install();
                boolean bewitchmentLoaded = ModList.get().isLoaded("bewitchment");
                if (bewitchmentLoaded) WickedProgress.install();
                boolean draconicLoaded = ModList.get().isLoaded("draconicevolution");
                if (draconicLoaded) DraconicProgress.install();
                boolean butcheryLoaded = ModList.get().isLoaded("butchery");
                if (butcheryLoaded) ButcherProgress.install();
                boolean projectRedLoaded = ModList.get().isLoaded("projectred_core");
                if (projectRedLoaded) ElectricianProgress.install();
                boolean mysticalLoaded = ModList.get().isLoaded("mysticalagriculture");
                if (mysticalLoaded) MysticismProgress.install();
                boolean psiLoaded = ModList.get().isLoaded("psi");
                if (psiLoaded) PsionicProgress.install();
                boolean dynamicsLoaded = ModList.get().isLoaded("integrateddynamics");
                if (dynamicsLoaded) IntegratorProgress.install();
                boolean pneumaticcraftLoaded = ModList.get().isLoaded("pneumaticcraft");
                if (pneumaticcraftLoaded) PneumaticsProgress.install();
                boolean nuclearcraftLoaded = ModList.get().isLoaded("nuclearcraft");
                if (nuclearcraftLoaded) NuclearProgress.install();
                boolean fancyTrinketsLoaded = ModList.get().isLoaded("fancytrinkets");
                if (fancyTrinketsLoaded) TrinksterProgress.install();
                boolean farmersDelightLoaded = ModList.get().isLoaded("farmersdelight");
                if (farmersDelightLoaded) ChefProgress.install();
                boolean refinedStorageLoaded = ModList.get().isLoaded("refinedstorage");
                if (refinedStorageLoaded) StoragousProgress.install();
                boolean hexereiLoaded = ModList.get().isLoaded("hexerei");
                if (hexereiLoaded) WickenProgress.install();
                boolean ae2Loaded = ModList.get().isLoaded("ae2");
                if (ae2Loaded) NetworkingProgress.install();
                boolean forbiddenArcanusLoaded = ModList.get().isLoaded("forbidden_arcanus");
                if (forbiddenArcanusLoaded) ArcaneProgress.install();
                boolean immersiveEngineeringLoaded = ModList.get().isLoaded("immersiveengineering");
                if (immersiveEngineeringLoaded) EngineerProgress.install();
                boolean qCraftLoaded = ModList.get().isLoaded("qcraft");
                if (qCraftLoaded) QuantumProgress.install();
                boolean psychedelicraftLoaded = ModList.get().isLoaded("psychedelicraft");
                if (psychedelicraftLoaded) DrugsProgress.install();
                boolean nomadicTentsLoaded = ModList.get().isLoaded("nomadictents");
                if (nomadicTentsLoaded) NomadicProgress.install();
                boolean occultismLoaded = ModList.get().isLoaded("occultism");
                if (occultismLoaded) OccultProgress.install();
                boolean projectELoaded = ModList.get().isLoaded("projecte");
                if (projectELoaded) EquivalenceProgress.install();
                boolean satiscraftoryLoaded = ModList.get().isLoaded("satiscraftory");
                if (satiscraftoryLoaded) OptimizationProgress.install();
                boolean aquacultureLoaded = ModList.get().isLoaded("aquaculture");
                if (aquacultureLoaded) FishingProgress.install();
                boolean naturesAuraLoaded = ModList.get().isLoaded("naturesaura");
                if (naturesAuraLoaded) NaturistProgress.install();
                boolean rootsClassicLoaded = ModList.get().isLoaded("rootsclassic");
                if (rootsClassicLoaded) DruidProgress.install();
                boolean extremeReactorsLoaded = ModList.get().isLoaded("bigreactors") && ModList.get().isLoaded("zerocore");
                if (extremeReactorsLoaded) ExtremismProgress.install();
                boolean terramityLoaded = ModList.get().isLoaded("terramity");
                if (terramityLoaded) AdventuringProgress.install();
                boolean thermalLoaded = ModList.get().isLoaded("thermal");
                if (thermalLoaded) ThermodynamicsProgress.install();
                boolean theurgyLoaded = ModList.get().isLoaded("theurgy");
                if (theurgyLoaded) TheurgyProgress.install();
                boolean witcheryLoaded = ModList.get().isLoaded("witchery");
                if (witcheryLoaded) WitcheryProgress.install();
                AdaptLegacyPlayerData.install();
                AuramAdapt.install(questsLoaded, thaumaturgeLoaded, astralLoaded, botaniaLoaded, bloodMagicLoaded, embersLoaded, malumLoaded, arsLoaded, enderIoLoaded, archiveLoaded, imperiumLoaded, nouveauLoaded, mekanismLoaded, tinkersLoaded, tomsLoaded, apotheosisLoaded, industrialForegoingLoaded, createLoaded, bewitchmentLoaded, draconicLoaded, butcheryLoaded, projectRedLoaded, mysticalLoaded, psiLoaded, dynamicsLoaded, pneumaticcraftLoaded, nuclearcraftLoaded, fancyTrinketsLoaded, farmersDelightLoaded, refinedStorageLoaded, hexereiLoaded, ae2Loaded, forbiddenArcanusLoaded, immersiveEngineeringLoaded, qCraftLoaded, psychedelicraftLoaded, nomadicTentsLoaded, occultismLoaded, projectELoaded, satiscraftoryLoaded, aquacultureLoaded, naturesAuraLoaded, rootsClassicLoaded, extremeReactorsLoaded, terramityLoaded, thermalLoaded, theurgyLoaded, witcheryLoaded);
                if (questsLoaded && thaumaturgeLoaded) {
                    ThaumcraftResearchTask.register();
                    ThaumcraftAspectReward.register();
                }
                if (questsLoaded && astralLoaded) AstralMilestoneTask.register();
                if (questsLoaded && botaniaLoaded) BotaniaMilestoneTask.register();
                if (questsLoaded && bloodMagicLoaded) BloodMagicMilestoneTask.register();
                if (questsLoaded && embersLoaded) EmbersMilestoneTask.register();
                if (questsLoaded && malumLoaded) MalumMilestoneTask.register();
                if (questsLoaded && arsLoaded) ArsMilestoneTask.register();
                if (questsLoaded && enderIoLoaded) EnderMilestoneTask.register();
                if (questsLoaded && archiveLoaded) ArchiveMilestoneTask.register();
                if (questsLoaded && imperiumLoaded) AlterationMilestoneTask.register();
                if (questsLoaded && nouveauLoaded) NouveauMilestoneTask.register();
                if (questsLoaded && mekanismLoaded) MekanistMilestoneTask.register();
                if (questsLoaded && tinkersLoaded) ForgingMilestoneTask.register();
                if (questsLoaded && tomsLoaded) AccountingMilestoneTask.register();
                if (questsLoaded && apotheosisLoaded) ApotheologyMilestoneTask.register();
                if (questsLoaded && industrialForegoingLoaded) IndustrialistMilestoneTask.register();
                if (questsLoaded && createLoaded) CreationistMilestoneTask.register();
                if (questsLoaded && bewitchmentLoaded) WickedMilestoneTask.register();
                if (questsLoaded && draconicLoaded) DraconicMilestoneTask.register();
                if (questsLoaded && butcheryLoaded) ButcherMilestoneTask.register();
                if (questsLoaded && projectRedLoaded) ElectricianMilestoneTask.register();
                if (questsLoaded && mysticalLoaded) MysticismMilestoneTask.register();
                if (questsLoaded && psiLoaded) PsionicMilestoneTask.register();
                if (questsLoaded && dynamicsLoaded) IntegratorMilestoneTask.register();
                if (questsLoaded && pneumaticcraftLoaded) PneumaticsMilestoneTask.register();
                if (questsLoaded && nuclearcraftLoaded) NuclearMilestoneTask.register();
                if (questsLoaded && fancyTrinketsLoaded) TrinksterMilestoneTask.register();
                if (questsLoaded && farmersDelightLoaded) ChefMilestoneTask.register();
                if (questsLoaded && refinedStorageLoaded) StoragousMilestoneTask.register();
                if (questsLoaded && hexereiLoaded) WickenMilestoneTask.register();
                if (questsLoaded && ae2Loaded) NetworkingMilestoneTask.register();
                if (questsLoaded && forbiddenArcanusLoaded) ArcaneMilestoneTask.register();
                if (questsLoaded && immersiveEngineeringLoaded) EngineerMilestoneTask.register();
                if (questsLoaded && qCraftLoaded) QuantumMilestoneTask.register();
                if (questsLoaded && psychedelicraftLoaded) DrugsMilestoneTask.register();
                if (questsLoaded && nomadicTentsLoaded) NomadicMilestoneTask.register();
                if (questsLoaded && occultismLoaded) OccultMilestoneTask.register();
                if (questsLoaded && projectELoaded) EquivalenceMilestoneTask.register();
                if (questsLoaded && satiscraftoryLoaded) OptimizationMilestoneTask.register();
                if (questsLoaded && aquacultureLoaded) FishingMilestoneTask.register();
                if (questsLoaded && naturesAuraLoaded) NaturistMilestoneTask.register();
                if (questsLoaded && rootsClassicLoaded) DruidMilestoneTask.register();
                if (questsLoaded && extremeReactorsLoaded) ExtremismMilestoneTask.register();
                if (questsLoaded && terramityLoaded) AdventuringMilestoneTask.register();
                if (questsLoaded && thermalLoaded) ThermodynamicsMilestoneTask.register();
                if (questsLoaded && theurgyLoaded) TheurgyMilestoneTask.register();
                if (questsLoaded && witcheryLoaded) WitcheryMilestoneTask.register();
                if (questsLoaded) {
                    AdaptQuestTypes.register();
                    DimensionMilestoneTask.register();
                    OriginQuests.register();
                }
            });
        }
    }

    @SubscribeEvent
    public void onRegister(RegisterEvent event) {
        if (event.getRegistryKey().equals(ForgeRegistries.Keys.ITEMS)) {
            // Iterate over a snapshot of the block registry
            for (Map.Entry<ResourceKey<Block>, Block> entry : ForgeRegistries.BLOCKS.getEntries()) {
                Block block = entry.getValue();
                ResourceLocation blockId = entry.getKey().location();
                String path = blockId.getPath();
                
                if (path.contains("_ore") || path.endsWith("_ore")) {
                    String namespace = blockId.getNamespace();
                    String newPath;

                    if (namespace.equals("minecraft")) {
                        newPath = path.replace("ore", "rock");
                    } else {
                        newPath = namespace + "_" + path.replace("ore", "rock");
                    }

                    if (newPath.equals(path)) {
                        newPath += "_rock";
                    }

                    newPath = newPath.replace("__", "_");
                    ResourceLocation newId = ResourceLocation.tryBuild(MODID, newPath);

                    event.register(ForgeRegistries.Keys.ITEMS, helper -> {
                        Item.Properties props = new Item.Properties();
                        RockItem rockItem = new RockItem(props);
                        helper.register(newId, rockItem);
                        GENERATED_ROCKS.add(newId);
                        ROCK_ITEM_TO_ORE_BLOCK.put(rockItem, block);
                        ORE_BLOCK_ID_TO_ROCK_ID.put(blockId, newId);
                        LOGGER.info("Generated Rock: {} from {}", newId, blockId);
                    });
                }
            }
        }
    }
}
