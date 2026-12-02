package art.arcane.auram.origin;

import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.reward.ItemReward;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.fml.ModList;

public final class KitchenSinkCastleLoot extends LootModifier {
    public static final Supplier<Codec<KitchenSinkCastleLoot>> CODEC = Suppliers.memoize(() ->
            RecordCodecBuilder.create(instance -> codecStart(instance).apply(instance, KitchenSinkCastleLoot::new)));

    private KitchenSinkCastleLoot(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (!ModList.get().isLoaded("ftbquests")) return loot;
        var origin = context.getParamOrNull(LootContextParams.ORIGIN);
        if (origin == null) return loot;
        var pos = BlockPos.containing(origin);
        var level = context.getLevel();
        var block = level.getBlockState(pos);
        if (!block.is(Blocks.BARREL)
                && (!(block.getBlock() instanceof ChestBlock) || block.getValue(ChestBlock.TYPE) == ChestType.RIGHT)) return loot;
        if (level.structureManager().getStructureWithPieceAt(pos, StructureSpawn.CASTLE.key).isValid()) {
            QuestRewards.addTo(loot, context.getRandom());
        }
        return loot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC.get();
    }

    private static final class QuestRewards {
        private static final long[] TOMS_STORAGE = {0x7AB100000000F001L, 0x7AB100000000F002L, 0x7AB100000000F003L};
        private static final long[] TINKERS_CONSTRUCT = {0x7AB000000000F001L, 0x7AB000000000F002L, 0x7AB000000000F003L};

        static void addTo(ObjectArrayList<ItemStack> loot, RandomSource random) {
            var file = ServerQuestFile.INSTANCE;
            if (file == null) return;
            roll(loot, random, file, TOMS_STORAGE);
            roll(loot, random, file, TINKERS_CONSTRUCT);
        }

        private static void roll(ObjectArrayList<ItemStack> loot, RandomSource random, ServerQuestFile file, long[] tables) {
            int rarity = random.nextInt(100);
            var table = file.getRewardTable(tables[rarity < 80 ? 0 : rarity < 97 ? 1 : 2]);
            if (table == null) return;
            // Copy the loot instead of claiming a quest reward for the player opening the container.
            for (var weighted : table.generateWeightedRandomRewards(random, 1, true)) {
                if (weighted.getReward() instanceof ItemReward reward && !reward.getItem().isEmpty() && reward.getCount() > 0) {
                    loot.add(reward.getItem().copyWithCount(reward.getCount()));
                }
            }
        }
    }
}
