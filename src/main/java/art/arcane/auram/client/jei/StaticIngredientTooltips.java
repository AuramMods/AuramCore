package art.arcane.auram.client.jei;

import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.forge.platform.FluidHelper;
import mezz.jei.gui.ingredients.ListElementInfoTooltip;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidType;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.spongepowered.asm.mixin.transformer.ClassInfo;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Static item hint lines are one input to the renderer. Forge events still receive the live player and full list. */
public final class StaticIngredientTooltips {
    private static final String ITEM_DESC = "(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Ljava/util/List;Lnet/minecraft/world/item/TooltipFlag;)V";
    private static final String BLOCK_DESC = ITEM_DESC.replace("level/Level;", "level/BlockGetter;");
    private enum Hint { LITERAL, BLOCK, LIVE }
    private static final Map<Item, List<Component>> hints = new IdentityHashMap<>();
    private static final Map<Fluid, FluidLines> fluids = new IdentityHashMap<>();
    private static final FluidHelper fluidHelper = new FluidHelper();
    private static IIngredientRenderer<?> stockFluidRenderer;
    private static final ThreadLocal<Boolean> extracting = new ThreadLocal<>();

    private StaticIngredientTooltips() {}

    private static final ClassValue<Hint> hintMethod = new ClassValue<>() {
        @Override protected Hint computeValue(Class<?> type) {
            boolean item = Item.class.isAssignableFrom(type);
            String desc = item ? ITEM_DESC : BLOCK_DESC;
            String srg = item ? "m_7373_" : "m_5871_";
            String internal = Type.getInternalName(type);
            try (InputStream in = type.getResourceAsStream("/" + internal + ".class")) {
                if (in == null || !ClassInfo.forName(internal).getAppliedMixins().isEmpty()) return Hint.LIVE;
                var node = new ClassNode();
                new ClassReader(in).accept(node, ClassReader.SKIP_FRAMES | ClassReader.SKIP_DEBUG);
                for (var method : node.methods) {
                    if (!method.desc.equals(desc) || !(method.name.equals(srg) || method.name.equals("appendHoverText"))) continue;
                    if (type == BlockItem.class) return hintMethod.get(Item.class) == Hint.LITERAL ? Hint.BLOCK : Hint.LIVE;
                    for (var instruction : method.instructions) {
                        int op = instruction.getOpcode();
                        if (op < 0 || op == Opcodes.ALOAD || op == Opcodes.POP || op == Opcodes.RETURN) continue;
                        if (instruction instanceof LdcInsnNode constant && constant.cst instanceof String) continue;
                        if (instruction instanceof FieldInsnNode field && op == Opcodes.GETSTATIC
                                && field.owner.equals("net/minecraft/ChatFormatting")) continue;
                        if (instruction instanceof MethodInsnNode call) {
                            if (op == Opcodes.INVOKESPECIAL && call.owner.equals(node.superName) && call.name.equals(method.name)
                                    && call.desc.equals(desc) && hintMethod.get(type.getSuperclass()) == Hint.LITERAL) continue;
                            if (call.owner.equals("java/util/List") && call.name.equals("add")
                                    && call.desc.equals("(Ljava/lang/Object;)Z")) continue;
                            if (call.owner.equals("net/minecraft/network/chat/Component")
                                    && call.desc.equals("(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;")
                                    && List.of("literal", "translatable", "m_237113_", "m_237115_").contains(call.name)) continue;
                            if (call.owner.equals("net/minecraft/network/chat/MutableComponent")
                                    && call.desc.equals("(Lnet/minecraft/ChatFormatting;)Lnet/minecraft/network/chat/MutableComponent;")) continue;
                        }
                        return Hint.LIVE;
                    }
                    return Hint.LITERAL;
                }
                if (type != Item.class && type != Block.class) return hintMethod.get(type.getSuperclass());
            } catch (Exception | LinkageError ignored) {
                // Unknown or transformed hooks use the live implementation.
            }
            return Hint.LIVE;
        }
    };

    static void prepare() {
        hints.clear();
        fluids.clear();
        for (Item item : BuiltInRegistries.ITEM) {
            var plan = hintMethod.get(item.getClass());
            if (plan == Hint.LIVE || (plan == Hint.BLOCK && (item.getClass() != BlockItem.class || hintMethod.get(((BlockItem) item).getBlock().getClass()) != Hint.LITERAL))) continue;
            try {
                List<Component> lines = new ArrayList<>();
                item.appendHoverText(new ItemStack(item), null, lines, TooltipFlag.Default.NORMAL.asCreative());
                hints.put(item, List.copyOf(lines));
                JeiTooltipTerms.prepare(lines.stream().map(Component::getString).toList());
            } catch (RuntimeException | LinkageError ignored) {
                // The normal renderer handles any context-sensitive implementation.
            }
        }
        for (var fluid : BuiltInRegistries.FLUID) {
            try {
                String name = fluidHelper.getDisplayName(new FluidStack(fluid, FluidType.BUCKET_VOLUME)).getString();
                String id = BuiltInRegistries.FLUID.getKey(fluid).toString();
                fluids.put(fluid, new FluidLines(name, Component.literal(name), Component.literal(id).withStyle(ChatFormatting.DARK_GRAY)));
                JeiTooltipTerms.prepare(List.of(name, id));
            } catch (RuntimeException | LinkageError ignored) {
                // A mod fluid may depend on the live world for its name.
            }
        }
    }

    static List<Component> hints(Item item) {
        return hints.getOrDefault(item, List.of());
    }

    public static void stockFluidRenderer(IIngredientRenderer<?> renderer) {
        if (ClassInfo.forName(Type.getInternalName(renderer.getClass())).getAppliedMixins().isEmpty()
                && ClassInfo.forName(Type.getInternalName(FluidHelper.class)).getAppliedMixins().isEmpty()) stockFluidRenderer = renderer;
    }

    public static boolean fluid(IIngredientRenderer<?> renderer, ITooltipBuilder tooltip, Object value, TooltipFlag flag) {
        if (renderer != stockFluidRenderer || !(tooltip instanceof ListElementInfoTooltip) || !(value instanceof FluidStack stack)
                || stack.isEmpty()) return false;
        var lines = fluids.get(stack.getFluid());
        if (lines == null || !lines.name.equals(fluidHelper.getDisplayName(stack).getString())) return false;
        tooltip.add(lines.display);
        if (flag.isAdvanced()) tooltip.add(lines.id);
        return true;
    }

    public static void render(Runnable work) {
        Boolean previous = extracting.get();
        extracting.set(true);
        try {
            work.run();
        } finally {
            if (previous == null) extracting.remove();
            else extracting.set(previous);
        }
    }

    public static boolean append(Item item, List<Component> tooltip) {
        if (extracting.get() == null) return false;
        var lines = hints.get(item);
        if (lines == null) return false;
        for (var line : lines) tooltip.add(line.copy());
        return true;
    }

    private record FluidLines(String name, Component display, Component id) {}
}
