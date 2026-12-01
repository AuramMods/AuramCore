package art.arcane.auram.origin;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ToolAction;
import net.minecraftforge.common.ToolActions;

import java.util.ArrayList;
import java.util.List;

public final class AristocratTools {
    public static final ResourceLocation JADE_HINT = ResourceLocation.fromNamespaceAndPath("auram", "aristocrat_tool_hint");
    private static final TagKey<Item> PRUNING_TOOLS =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("auram", "aristocrat_pruning_tools"));

    private AristocratTools() {}

    public enum Tool {
        PICKAXE(ToolActions.PICKAXE_DIG), SHOVEL(ToolActions.SHOVEL_DIG), AXE(ToolActions.AXE_DIG),
        HOE(ToolActions.HOE_DIG), SHEARS(ToolActions.SHEARS_DIG), SWORD(ToolActions.SWORD_DIG);

        private final ToolAction action;

        Tool(ToolAction action) {
            this.action = action;
        }

        public String translationKey() {
            return "auram.aristocrat.tool." + name().toLowerCase(java.util.Locale.ROOT);
        }

        boolean accepts(ItemStack stack) {
            return stack.canPerformAction(action) || this == SHEARS && stack.is(PRUNING_TOOLS);
        }
    }

    public static List<Tool> matching(BlockState state) {
        if (state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS) || state.is(BlockTags.CROPS)
                || state.is(BlockTags.WOOL) || state.getBlock() instanceof BushBlock || state.getBlock() instanceof VineBlock) {
            return List.of(Tool.SHEARS);
        }
        var accepted = new ArrayList<Tool>(2);
        if (state.is(BlockTags.MINEABLE_WITH_PICKAXE)) accepted.add(Tool.PICKAXE);
        if (state.is(BlockTags.MINEABLE_WITH_SHOVEL)) accepted.add(Tool.SHOVEL);
        if (state.is(BlockTags.MINEABLE_WITH_AXE)) accepted.add(Tool.AXE);
        if (state.is(BlockTags.MINEABLE_WITH_HOE)) accepted.add(Tool.HOE);
        if (state.is(net.minecraft.world.level.block.Blocks.COBWEB)) {
            accepted.add(Tool.SHEARS);
            accepted.add(Tool.SWORD);
        }
        return accepted;
    }

    public static boolean canBreak(ItemStack stack, BlockState state, List<Tool> matching) {
        if (state.requiresCorrectToolForDrops() && !stack.isCorrectToolForDrops(state)) return false;
        if (matching.isEmpty()) return true;
        return matching.stream().anyMatch(tool -> tool.accepts(stack))
                || !matching.contains(Tool.SHEARS) && stack.isCorrectToolForDrops(state);
    }
}
