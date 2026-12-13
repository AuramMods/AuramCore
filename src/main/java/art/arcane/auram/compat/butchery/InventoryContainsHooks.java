package art.arcane.auram.compat.butchery;

import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.transformer.meta.MixinMerged;
import org.spongepowered.asm.util.Annotations;

public final class InventoryContainsHooks {
    private static final String MARKER = "art/arcane/auram/compat/butchery/StandardContainsInventory";
    private static final String CURIOS = "top.theillusivec4.curios.mixin.core.MixinInventory";
    private static final String STACK_TEST = "(Lnet/minecraft/world/item/ItemStack;)Z";

    private InventoryContainsHooks() {}

    public static void markStandardLookup(ClassNode inventory) {
        for (MethodNode method : inventory.methods) {
            if (!method.desc.equals(STACK_TEST) || !(method.name.equals("m_36063_") || method.name.equals("contains"))) continue;
            if (Annotations.getVisible(method, MixinMerged.class) != null) return; // An overwrite owns the entire check.
            int curiosHooks = 0;
            for (var instruction : method.instructions) {
                if (!(instruction instanceof MethodInsnNode call) || !call.owner.equals(inventory.name)) continue;
                if (!call.name.endsWith("curios$containsStack")) return;
                MethodNode handler = inventory.methods.stream()
                        .filter(m -> m.name.equals(call.name) && m.desc.equals(call.desc)).findFirst().orElse(null);
                if (handler == null) return;
                var origin = Annotations.getVisible(handler, MixinMerged.class);
                if (origin == null || !CURIOS.equals(Annotations.getValue(origin, "mixin"))) return;
                curiosHooks++;
            }
            if (curiosHooks == 1) {
                inventory.interfaces.add(MARKER);
                if (inventory.signature != null) inventory.signature += "L" + MARKER + ";";
            }
            return;
        }
    }
}
