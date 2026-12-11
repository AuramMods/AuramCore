package art.arcane.auram.compat.fallingtrees;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Natural stems and their caps. Several mods grow different caps on the vanilla stem. */
public final class MushroomFamilies {
    private static final Map<ResourceLocation, Set<ResourceLocation>> CAPS_BY_STEM = new HashMap<>();
    private static final Map<ResourceLocation, Set<ResourceLocation>> CAP_VARIANTS = new HashMap<>();

    private static final Set<ResourceLocation> GLOB_STEMS = Set.of(ResourceLocation.parse("midnight:glob_fungus_stem"),
            ResourceLocation.parse("midnight:infested_glob_fungus_stem"));

    static {
        family("minecraft:mushroom_stem", "red_mushroom_block");
        family("minecraft:mushroom_stem", "brown_mushroom_block");
        family("minecraft:crimson_stem", "nether_wart_block", "shroomlight");
        family("minecraft:warped_stem", "warped_wart_block", "shroomlight");
        family("twilightforest:huge_mushgloom_stem", "huge_mushgloom");
        for (String color : new String[]{"yellow", "green", "pink", "blue"}) {
            String cap = color + "_bioshroom_block";
            family("regions_unexplored:" + color + "_bioshroom_stem", cap, "glowing_" + cap);
        }
        for (String kind : new String[]{"bogshroom", "dewshroom", "moonshroom", "nightshroom", "viridshroom", "glob_fungus"}) {
            family("midnight:" + kind + "_stem", kind + "_cap");
        }
        family("midnight:infested_glob_fungus_stem", "glob_fungus_cap");
        family("quark:glow_shroom_stem", "glow_shroom_block", "glow_shroom_ring");
        family("aether_redux:jellyshroom_stem", "jellyshroom_jelly_block");
        family("ad_astra:aeronos_stem", "aeronos_cap");
        family("ad_astra:strophar_stem", "strophar_cap");
        family("astral_dimension:void_mushroom_stem", "void_mushroom_block", "void_mushroom_block_bottom");
        for (String cap : new String[]{"conk_fungus_block", "phosphor_fungus_block", "stinkhorn_mushroom_block",
                "white_stinkhorn_mushroom_block", "milly_bubcap_block"}) {
            family("verdant:cave_mushroom_stem", cap);
        }
        family("verdant:cave_mushroom_stem", "phosphor_fungus_block", "phosphor_shroomlight");
        for (String stem : new String[]{"minecraft:mushroom_stem", "biomeswevegone:white_mushroom_stem",
                "biomeswevegone:brown_mushroom_stem"}) {
            for (String cap : new String[]{"green_mushroom_block", "death_cap_mushroom_block", "weeping_milkcap_mushroom_block"}) {
                family(stem, "biomeswevegone:" + cap);
            }
        }
        for (String cap : new String[]{"biomesoplenty:glowshroom_block", "biomesoplenty:toadstool_block",
                "deep_aether:lightcap_mushroom_block", "natures_spirit:shiitake_mushroom_block",
                "nuclearcraft:glowing_mushroom_block"}) {
            family("minecraft:mushroom_stem", cap);
        }
    }

    private MushroomFamilies() {}

    private static void family(String stemName, String... capNames) {
        ResourceLocation stem = ResourceLocation.parse(stemName);
        Set<ResourceLocation> caps = new HashSet<>();
        for (String name : capNames) {
            caps.add(name.contains(":") ? ResourceLocation.parse(name) : ResourceLocation.fromNamespaceAndPath(stem.getNamespace(), name));
        }
        CAPS_BY_STEM.computeIfAbsent(stem, ignored -> new HashSet<>()).addAll(caps);
        for (ResourceLocation cap : caps) {
            CAP_VARIANTS.computeIfAbsent(cap, ignored -> new HashSet<>()).addAll(caps);
        }
    }

    public static boolean isStem(Block block) {
        return CAPS_BY_STEM.containsKey(ForgeRegistries.BLOCKS.getKey(block));
    }

    public static boolean isMixedGlobStem(Block candidate, Block cut) {
        return GLOB_STEMS.contains(ForgeRegistries.BLOCKS.getKey(cut))
                && GLOB_STEMS.contains(ForgeRegistries.BLOCKS.getKey(candidate));
    }

    public static boolean isCap(Block block) {
        return CAP_VARIANTS.containsKey(ForgeRegistries.BLOCKS.getKey(block));
    }

    public static boolean acceptsCanopy(Block stem, Block cap) {
        Set<ResourceLocation> caps = CAPS_BY_STEM.get(ForgeRegistries.BLOCKS.getKey(stem));
        return caps != null && caps.contains(ForgeRegistries.BLOCKS.getKey(cap));
    }

    public static boolean sameCap(Block first, Block second) {
        Set<ResourceLocation> variants = CAP_VARIANTS.get(ForgeRegistries.BLOCKS.getKey(first));
        return variants != null && variants.contains(ForgeRegistries.BLOCKS.getKey(second));
    }
}
