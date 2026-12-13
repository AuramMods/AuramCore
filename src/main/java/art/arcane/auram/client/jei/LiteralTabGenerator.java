package art.arcane.auram.client.jei;

import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.registries.RegistryObject;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.spongepowered.asm.mixin.transformer.ClassInfo;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Map;

/** Recognize mod generators consisting solely of a straight-line list of registered items. */
final class LiteralTabGenerator {
    private static final String FACTORY = "()" + Type.getDescriptor(CreativeModeTab.DisplayItemsGenerator.class);
    private static final String OUTPUT = Type.getInternalName(CreativeModeTab.Output.class);
    private static final String ITEM = Type.getDescriptor(ItemLike.class);
    private static final String VISIBILITY = Type.getDescriptor(CreativeModeTab.TabVisibility.class);
    private static final String REGISTRY_OBJECT = Type.getInternalName(RegistryObject.class);
    private static final ClassValue<Boolean> HOSTS = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> host) {
            String name = Type.getInternalName(host);
            try (InputStream in = host.getResourceAsStream("/" + name + ".class")) {
                if (in == null || !ClassInfo.forName(name).getAppliedMixins().isEmpty()) return false;
                var node = new ClassNode();
                new ClassReader(in).accept(node, ClassReader.SKIP_FRAMES | ClassReader.SKIP_DEBUG);
                return allGeneratorsLiteral(host, node);
            } catch (IOException | ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                return false;
            }
        }
    };

    private LiteralTabGenerator() {}

    static boolean matches(CreativeModeTab.DisplayItemsGenerator generator) {
        var type = generator.getClass();
        return type.isHidden() && type.getDeclaredFields().length == 0 && HOSTS.get(type.getNestHost());
    }

    private static boolean allGeneratorsLiteral(Class<?> host, ClassNode node) throws ReflectiveOperationException {
        // A VM lambda's implementing method isn't public API. Admit the host only when
        // every non-capturing factory for this interface targets an audited method.
        Map<String, MethodNode> methods = new HashMap<>();
        for (var method : node.methods) methods.put(method.name + method.desc, method);
        boolean found = false;
        for (var method : node.methods) {
            for (var instruction : method.instructions) {
                if (!(instruction instanceof InvokeDynamicInsnNode call) || !FACTORY.equals(call.desc)) continue;
                if (!call.bsm.getOwner().equals("java/lang/invoke/LambdaMetafactory")
                        || !(call.bsmArgs[1] instanceof Handle target) || target.getTag() != Opcodes.H_INVOKESTATIC
                        || !target.getOwner().equals(node.name)) return false;
                var body = methods.get(target.getName() + target.getDesc());
                if (body == null || !literal(host, body)) return false;
                found = true;
            }
        }
        return found;
    }

    private static boolean literal(Class<?> host, MethodNode method) throws ReflectiveOperationException {
        for (var insn : method.instructions) {
            int op = insn.getOpcode();
            if (op < 0 || op == Opcodes.RETURN || op == Opcodes.CHECKCAST) continue;
            if (insn instanceof VarInsnNode load && op == Opcodes.ALOAD && load.var == 1) continue;
            if (insn instanceof FieldInsnNode field && op == Opcodes.GETSTATIC) {
                if (VISIBILITY.equals(field.desc) && field.owner.equals(Type.getInternalName(CreativeModeTab.TabVisibility.class))) continue;
                if (!field.desc.equals(Type.getDescriptor(RegistryObject.class))) return false;
                var owner = Class.forName(field.owner.replace('/', '.'), false, host.getClassLoader());
                if (!Modifier.isFinal(owner.getDeclaredField(field.name).getModifiers())) return false;
                continue;
            }
            if (insn instanceof MethodInsnNode call) {
                if (call.owner.equals(REGISTRY_OBJECT) && call.name.equals("get")
                        && call.desc.equals("()Ljava/lang/Object;")) continue;
                if (call.owner.equals(OUTPUT) && (call.desc.equals("(" + ITEM + ")V")
                        || call.desc.equals("(" + ITEM + VISIBILITY + ")V"))) continue;
            }
            return false;
        }
        return true;
    }
}
