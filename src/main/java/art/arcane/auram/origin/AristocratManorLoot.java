package art.arcane.auram.origin;

import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Set;

public final class AristocratManorLoot extends LootModifier {
    public static final Supplier<Codec<AristocratManorLoot>> CODEC = Suppliers.memoize(() ->
            RecordCodecBuilder.create(instance -> codecStart(instance).apply(instance, AristocratManorLoot::new)));
    private static final Set<ResourceLocation> CHEST_TABLES = Set.of(
            ResourceLocation.parse("trek:overworld/rare/wooden_manor/default_loot"),
            ResourceLocation.parse("trek:overworld/rare/wooden_manor/blacksmith"),
            ResourceLocation.parse("trek:overworld/rare/villager_castle/bedroom"));
    private static final List<ResourceLocation> COMPONENTS = List.of(
            "roh_core", "roh_enhancer", "roh_amplifier", "roh_accelerator",
            "roh_blood_tap", "roh_energy_tap", "roh_mana_tap", "roh_starlight_tap", "roh_vis_tap")
            .stream().map(path -> ResourceLocation.fromNamespaceAndPath("imperium", path)).toList();

    private AristocratManorLoot(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (!CHEST_TABLES.contains(context.getQueriedLootTableId())) return loot;
        var origin = context.getParamOrNull(LootContextParams.ORIGIN);
        if (origin == null) return loot;
        var position = BlockPos.containing(origin);
        var level = context.getLevel();
        var block = level.getBlockState(position);
        // Each half has a table, but the player opens the two halves as one chest.
        if (!(block.getBlock() instanceof ChestBlock) || block.getValue(ChestBlock.TYPE) == ChestType.RIGHT
                || !level.structureManager().getStructureWithPieceAt(position, StructureSpawn.MANOR.key).isValid()) return loot;

        var random = context.getRandom();
        if (random.nextFloat() < 0.15F) loot.add(new ItemStack(Items.OBSIDIAN, random.nextIntBetweenInclusive(16, 32)));
        if (random.nextFloat() < 0.10F) loot.add(new ItemStack(Items.LAPIS_LAZULI, random.nextIntBetweenInclusive(10, 20)));
        if (random.nextFloat() < 0.05F) loot.add(new ItemStack(Items.LAPIS_BLOCK, random.nextIntBetweenInclusive(2, 5)));

        var components = COMPONENTS.stream().map(ForgeRegistries.ITEMS::getValue)
                .filter(item -> item != null && item != Items.AIR).toList();
        if (!components.isEmpty()) loot.add(new ItemStack(components.get(random.nextInt(components.size()))));
        return loot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC.get();
    }
}
