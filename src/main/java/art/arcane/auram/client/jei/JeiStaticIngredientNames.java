package art.arcane.auram.client.jei;

import art.arcane.auram.Auram;
import mezz.jei.common.util.StringUtil;
import mezz.jei.common.util.Translator;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import java.util.IdentityHashMap;
import java.util.Map;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class JeiStaticIngredientNames {
    private static final boolean ENABLED = !Boolean.getBoolean("auram.join.disableJeiScheduling");
    private static Map<Item, String> names = Map.of();
    private static Language language;

    private JeiStaticIngredientNames() {}

    @SubscribeEvent
    public static void warmAtTitle(TickEvent.ClientTickEvent event) {
        if (!ENABLED || event.phase != TickEvent.Phase.END || language == Language.getInstance()
                || !ModList.get().isLoaded("jei")) return;
        var client = Minecraft.getInstance();
        if (client.level != null || client.screen == null || client.getOverlay() != null) return;
        Map<Item, String> prepared = new IdentityHashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            // Subclasses may name their stacks using level data, NBT, or other client state.
            if (item.getClass() == Item.class
                    || (item.getClass() == BlockItem.class && ((BlockItem) item).getBlock().getClass() == Block.class)) {
                prepared.put(item, Translator.toLowercaseWithLocale(
                        StringUtil.removeChatFormatting(Component.translatable(item.getDescriptionId()).getString())));
            }
        }
        language = Language.getInstance();
        names = prepared;
    }

    public static String searchName(ItemStack stack) {
        return language == Language.getInstance() && !stack.isEmpty() && !stack.hasTag() ? names.get(stack.getItem()) : null;
    }
}
