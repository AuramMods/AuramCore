package art.arcane.auram.compat.adapt;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Reads a mixin's bytecode and reports the first member, handler method, injection point or constant that its Adapt
 * target class no longer has, so a cosmetic hook can be left out instead of failing the game when Adapt changes.
 */
public final class AdaptHookCheck {
    private static final String SHADOW = "Lorg/spongepowered/asm/mixin/Shadow;";
    private static final String ACCESSOR = "Lorg/spongepowered/asm/mixin/gen/Accessor;";
    private static final String INVOKER = "Lorg/spongepowered/asm/mixin/gen/Invoker;";
    private static final Set<String> INJECTORS = Set.of(
            "Lorg/spongepowered/asm/mixin/injection/Inject;",
            "Lorg/spongepowered/asm/mixin/injection/Redirect;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyArg;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyArgs;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyVariable;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyConstant;",
            "Lcom/llamalad7/mixinextras/injector/wrapoperation/WrapOperation;",
            "Lcom/llamalad7/mixinextras/injector/WrapWithCondition;",
            "Lcom/llamalad7/mixinextras/injector/ModifyExpressionValue;",
            "Lcom/llamalad7/mixinextras/injector/ModifyReturnValue;",
            "Lcom/llamalad7/mixinextras/injector/wrapmethod/WrapMethod;");

    private AdaptHookCheck() {}

    /**
     * The first part of {@code mixin} that {@code target} cannot satisfy, or null when all of it is present.
     * {@code classes} returns a class by internal name, or null, and is used to find shadowed members on superclasses.
     */
    public static String mismatch(ClassNode mixin, ClassNode target, Function<String, ClassNode> classes) {
        for (FieldNode field : mixin.fields) {
            if (has(field.visibleAnnotations, field.invisibleAnnotations, SHADOW)
                    && !hasField(target, field.name, field.desc, classes)) {
                return "field " + field.name + " is gone";
            }
        }
        for (MethodNode method : mixin.methods) {
            String problem = methodMismatch(method, target, classes);
            if (problem != null) return problem;
        }
        return null;
    }

    private static String methodMismatch(MethodNode method, ClassNode target, Function<String, ClassNode> classes) {
        for (AnnotationNode annotation : annotations(method)) {
            if (annotation.desc.equals(SHADOW) && !hasMethod(target, method.name, method.desc, classes)) {
                return "method " + method.name + method.desc + " is gone";
            }
            if (annotation.desc.equals(ACCESSOR)) {
                String name = memberName(annotation, method.name, "get", "set", "is");
                if (!hasField(target, name, null, classes)) return "field " + name + " is gone";
            }
            if (annotation.desc.equals(INVOKER)) {
                String name = memberName(annotation, method.name, "call", "invoke");
                if (!hasMethod(target, name, null, classes)) return "method " + name + " is gone";
            }
            if (INJECTORS.contains(annotation.desc)) {
                String problem = injectorMismatch(annotation, target);
                if (problem != null) return method.name + ": " + problem;
            }
        }
        return null;
    }

    private static String injectorMismatch(AnnotationNode injector, ClassNode target) {
        List<String> selectors = strings(value(injector, "method"));
        List<MethodNode> methods = new ArrayList<>();
        for (MethodNode candidate : target.methods) {
            for (String selector : selectors) {
                if (selects(selector, candidate)) {
                    methods.add(candidate);
                    break;
                }
            }
        }
        if (methods.isEmpty()) return "no method " + String.join(" or ", selectors);
        for (AnnotationNode at : annotationList(value(injector, "at"))) {
            String point = (String) value(at, "value");
            String reference = (String) value(at, "target");
            if (reference != null && !reaches(methods, point, reference)) return point + " " + reference + " is gone";
        }
        for (AnnotationNode constant : annotationList(value(injector, "constant"))) {
            Object expected = constantValue(constant);
            if (expected != null && !loads(methods, expected)) return "constant " + expected + " is gone";
        }
        return null;
    }

    private static boolean selects(String selector, MethodNode method) {
        String member = selector.startsWith("L") && selector.indexOf(';') > 0 ? selector.substring(selector.indexOf(';') + 1) : selector;
        int paren = member.indexOf('(');
        if (paren < 0) return method.name.equals(member);
        return method.name.equals(member.substring(0, paren)) && method.desc.equals(member.substring(paren));
    }

    private static boolean reaches(List<MethodNode> methods, String point, String reference) {
        for (MethodNode method : methods) {
            for (AbstractInsnNode instruction : method.instructions) {
                if (point.startsWith("INVOKE") && instruction instanceof MethodInsnNode call
                        && reference.equals("L" + call.owner + ";" + call.name + call.desc)) return true;
                if (point.equals("FIELD") && instruction instanceof FieldInsnNode field
                        && reference.equals("L" + field.owner + ";" + field.name + ":" + field.desc)) return true;
                if (point.equals("NEW") && constructs(instruction, reference)) return true;
            }
        }
        return !point.startsWith("INVOKE") && !point.equals("FIELD") && !point.equals("NEW");
    }

    private static boolean constructs(AbstractInsnNode instruction, String reference) {
        if (!reference.startsWith("(")) {
            String type = reference.startsWith("L") ? reference.substring(1, reference.length() - 1) : reference;
            return instruction instanceof TypeInsnNode created && instruction.getOpcode() == Opcodes.NEW && created.desc.equals(type);
        }
        int close = reference.indexOf(')');
        String type = reference.substring(close + 2, reference.length() - 1);
        return instruction instanceof MethodInsnNode call && call.name.equals("<init>") && call.owner.equals(type)
                && call.desc.equals(reference.substring(0, close + 1) + "V");
    }

    private static Object constantValue(AnnotationNode constant) {
        for (String key : List.of("intValue", "floatValue", "longValue", "doubleValue", "stringValue")) {
            Object value = value(constant, key);
            if (value != null) return value;
        }
        return null;
    }

    private static boolean loads(List<MethodNode> methods, Object expected) {
        for (MethodNode method : methods) {
            for (AbstractInsnNode instruction : method.instructions) {
                if (expected.equals(constant(instruction))) return true;
            }
        }
        return false;
    }

    private static Object constant(AbstractInsnNode instruction) {
        if (instruction instanceof LdcInsnNode ldc) return ldc.cst;
        if (instruction instanceof IntInsnNode push && instruction.getOpcode() != Opcodes.NEWARRAY) return push.operand;
        if (instruction instanceof InsnNode) {
            int opcode = instruction.getOpcode();
            if (opcode >= Opcodes.ICONST_M1 && opcode <= Opcodes.ICONST_5) return opcode - Opcodes.ICONST_0;
            if (opcode == Opcodes.LCONST_0 || opcode == Opcodes.LCONST_1) return (long) (opcode - Opcodes.LCONST_0);
            if (opcode >= Opcodes.FCONST_0 && opcode <= Opcodes.FCONST_2) return (float) (opcode - Opcodes.FCONST_0);
            if (opcode == Opcodes.DCONST_0 || opcode == Opcodes.DCONST_1) return (double) (opcode - Opcodes.DCONST_0);
        }
        return null;
    }

    private static boolean hasField(ClassNode owner, String name, String desc, Function<String, ClassNode> classes) {
        for (ClassNode type = owner; type != null; type = type.superName == null ? null : classes.apply(type.superName)) {
            for (FieldNode field : type.fields) {
                if (field.name.equals(name) && (desc == null || field.desc.equals(desc))) return true;
            }
        }
        return false;
    }

    private static boolean hasMethod(ClassNode owner, String name, String desc, Function<String, ClassNode> classes) {
        for (ClassNode type = owner; type != null; type = type.superName == null ? null : classes.apply(type.superName)) {
            for (MethodNode method : type.methods) {
                if (method.name.equals(name) && (desc == null || method.desc.equals(desc))) return true;
            }
        }
        return false;
    }

    private static String memberName(AnnotationNode annotation, String method, String... prefixes) {
        Object named = value(annotation, "value");
        if (named instanceof String name && !name.isEmpty()) return name;
        for (String prefix : prefixes) {
            if (method.startsWith(prefix) && method.length() > prefix.length()) {
                String rest = method.substring(prefix.length());
                return Character.toLowerCase(rest.charAt(0)) + rest.substring(1);
            }
        }
        return method;
    }

    private static List<AnnotationNode> annotations(MethodNode method) {
        List<AnnotationNode> all = new ArrayList<>();
        if (method.visibleAnnotations != null) all.addAll(method.visibleAnnotations);
        if (method.invisibleAnnotations != null) all.addAll(method.invisibleAnnotations);
        return all;
    }

    private static boolean has(List<AnnotationNode> visible, List<AnnotationNode> invisible, String desc) {
        for (List<AnnotationNode> list : List.of(visible == null ? List.<AnnotationNode>of() : visible,
                invisible == null ? List.<AnnotationNode>of() : invisible)) {
            for (AnnotationNode annotation : list) {
                if (annotation.desc.equals(desc)) return true;
            }
        }
        return false;
    }

    private static Object value(AnnotationNode annotation, String key) {
        if (annotation.values == null) return null;
        for (int index = 0; index + 1 < annotation.values.size(); index += 2) {
            if (annotation.values.get(index).equals(key)) return annotation.values.get(index + 1);
        }
        return null;
    }

    private static List<String> strings(Object value) {
        List<String> strings = new ArrayList<>();
        if (value instanceof String single) strings.add(single);
        if (value instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof String text) strings.add(text);
            }
        }
        return strings;
    }

    private static List<AnnotationNode> annotationList(Object value) {
        List<AnnotationNode> annotations = new ArrayList<>();
        if (value instanceof AnnotationNode single) annotations.add(single);
        if (value instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof AnnotationNode annotation) annotations.add(annotation);
            }
        }
        return annotations;
    }
}
