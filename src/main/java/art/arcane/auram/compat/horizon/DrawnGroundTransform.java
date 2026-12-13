package art.arcane.auram.compat.horizon;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;

/** Changes the private store's key type in place, leaving decisions, callbacks and pruning in DrawnGround. */
public final class DrawnGroundTransform {
    private static final String STORE = "art/arcane/auram/client/horizon/GroundChunkStore";
    private static final String STORE_DESC = "L" + STORE + ";";
    private static final String MAP = "java/util/concurrent/ConcurrentHashMap";

    private DrawnGroundTransform() {}

    public static void apply(ClassNode target) {
        FieldNode chunks = target.fields.stream().filter(field -> field.name.equals("CHUNKS")).findFirst().orElseThrow();
        chunks.desc = STORE_DESC;
        chunks.signature = null;
        for (MethodNode method : target.methods) {
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof FieldInsnNode field) || !field.owner.equals(target.name)
                        || !field.name.equals(chunks.name)) continue;
                field.desc = STORE_DESC;
                if (field.getOpcode() == Opcodes.PUTSTATIC) {
                    // new ConcurrentHashMap(); dup; invokespecial <init>; putstatic CHUNKS
                    MethodInsnNode init = (MethodInsnNode) previous(field);
                    TypeInsnNode allocation = (TypeInsnNode) previous(previous(init));
                    allocation.desc = STORE;
                    init.owner = STORE;
                } else {
                    changeAccess(method, field);
                }
            }
        }
    }

    private static void changeAccess(MethodNode method, FieldInsnNode load) {
        for (AbstractInsnNode node = load.getNext(); node != null;) {
            AbstractInsnNode next = node.getNext();
            if (node instanceof MethodInsnNode call && call.owner.equals("java/lang/Long") && call.name.equals("valueOf")) {
                method.instructions.remove(call);
                method.maxStack++; // The key now occupies two operand slots through the call.
            } else if (node instanceof MethodInsnNode call && call.owner.equals(MAP)) {
                call.owner = STORE;
                switch (call.name) {
                    case "get", "remove" -> call.desc = "(J)Ljava/lang/Object;";
                    case "computeIfAbsent" -> {
                        // The existing method reference is Chunk::new with a primitive long constructor.
                        InvokeDynamicInsnNode factory = (InvokeDynamicInsnNode) previous(call);
                        factory.desc = "()Ljava/util/function/LongFunction;";
                        factory.bsmArgs[0] = Type.getMethodType("(J)Ljava/lang/Object;");
                        Type chunk = ((Type) factory.bsmArgs[2]).getReturnType();
                        factory.bsmArgs[2] = Type.getMethodType(chunk, Type.LONG_TYPE);
                        call.desc = "(JLjava/util/function/LongFunction;)Ljava/lang/Object;";
                    }
                    case "keySet" -> useKeySnapshot(method, call);
                    case "size", "clear", "values" -> { }
                    default -> throw new IllegalStateException("Unsupported DrawnGround store method " + call.name);
                }
                return;
            }
            node = next;
        }
        throw new IllegalStateException("Missing DrawnGround store operation in " + method.name);
    }

    private static void useKeySnapshot(MethodNode method, MethodInsnNode call) {
        // Replace keySet().stream().mapToLong(Long::longValue).toArray() with the primitive snapshot.
        AbstractInsnNode stream = next(call);
        AbstractInsnNode unbox = next(stream);
        AbstractInsnNode map = next(unbox);
        AbstractInsnNode array = next(map);
        if (!(stream instanceof MethodInsnNode s && s.name.equals("stream") && unbox instanceof InvokeDynamicInsnNode
                && map instanceof MethodInsnNode m && m.name.equals("mapToLong")
                && array instanceof MethodInsnNode a && a.name.equals("toArray"))) {
            throw new IllegalStateException("Unsupported DrawnGround pruning key traversal");
        }
        call.name = "keys";
        call.desc = "()[J";
        method.instructions.remove(stream);
        method.instructions.remove(unbox);
        method.instructions.remove(map);
        method.instructions.remove(array);
    }

    private static AbstractInsnNode previous(AbstractInsnNode instruction) {
        do { instruction = instruction.getPrevious(); } while (instruction.getOpcode() < 0);
        return instruction;
    }

    private static AbstractInsnNode next(AbstractInsnNode instruction) {
        do { instruction = instruction.getNext(); } while (instruction.getOpcode() < 0);
        return instruction;
    }
}
