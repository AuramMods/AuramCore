package art.arcane.auram.origin;

import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.reward.ItemReward;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.fml.ModList;

import java.util.Map;

public final class CloudCitadelLoot extends LootModifier {
    public static final Supplier<Codec<CloudCitadelLoot>> CODEC = Suppliers.memoize(() ->
            RecordCodecBuilder.create(instance -> codecStart(instance).apply(instance, CloudCitadelLoot::new)));

    private enum ChestLoot { SUPPLY, NORMAL, TREASURE }

    private static final Map<ResourceLocation, ChestLoot> CHEST_TABLES = Map.of(
            table("supply"), ChestLoot.SUPPLY,
            table("normal"), ChestLoot.NORMAL,
            table("treasure"), ChestLoot.TREASURE);

    private CloudCitadelLoot(LootItemCondition[] conditions) {
        super(conditions);
    }

    private static ResourceLocation table(String kind) {
        return ResourceLocation.fromNamespaceAndPath("aether_villages", "chests/olympic_citadel/olympic_citadel_" + kind);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        var kind = CHEST_TABLES.get(context.getQueriedLootTableId());
        var origin = context.getParamOrNull(LootContextParams.ORIGIN);
        if (kind == null || origin == null || !ModList.get().isLoaded("ftbquests")) return loot;
        var level = context.getLevel();
        var pos = BlockPos.containing(origin);
        var block = level.getBlockState(pos);
        if (!(block.getBlock() instanceof ChestBlock) || block.getValue(ChestBlock.TYPE) == ChestType.RIGHT) return loot;
        if (level.structureManager().getStructureWithPieceAt(pos, StructureSpawn.CITADEL.key).isValid()) {
            QuestRewards.addTo(loot, context.getRandom(), kind);
        }
        return loot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC.get();
    }

    private static final class QuestRewards {
        private static final long WORKSHOP_SUPPLIES = 0x7AD2050000000200L;
        private static final long[] COMMON_TABLES = {
                0x7AB200000000F001L, // Apotheosis
                0x7AAA00000000F001L, // Ars Magica Legacy
                0x7AAE00000000F001L, // Ars Nouveau
                0x7A5A00000000F001L, // Astral Sorcery
                0x7AAF00000000F001L, // Mekanism
                0x7AF800000000F001L, // Refined Storage
                0x7B0600000000F001L  // Extreme Reactors
        };

        static void addTo(ObjectArrayList<ItemStack> loot, RandomSource random, ChestLoot kind) {
            var file = ServerQuestFile.INSTANCE;
            if (file == null) return;
            if (kind != ChestLoot.NORMAL) {
                var quest = file.getQuest(WORKSHOP_SUPPLIES);
                if (quest != null) {
                    var supplies = quest.getRewards().stream()
                            .filter(ItemReward.class::isInstance).map(ItemReward.class::cast)
                            .filter(reward -> !reward.getItem().isEmpty() && reward.getCount() > 0)
                            .toList();
                    if (!supplies.isEmpty()) OriginRewardLoot.addItem(loot, supplies.get(random.nextInt(supplies.size())));
                }
            }
            if (kind == ChestLoot.TREASURE || kind == ChestLoot.NORMAL && random.nextBoolean()) {
                long table = COMMON_TABLES[random.nextInt(COMMON_TABLES.length)];
                OriginRewardLoot.rollTable(loot, random, file.getRewardTable(table));
            }
        }
    }
}
