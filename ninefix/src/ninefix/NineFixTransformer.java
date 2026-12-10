package ninefix;

import java.util.ArrayList;
import java.util.List;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

import net.minecraft.launchwrapper.IClassTransformer;

/** Runs after FML's deobfuscation (sorting index 1001), so the classes it sees use SRG names. */
public class NineFixTransformer implements IClassTransformer, Opcodes {
    private static final String HOOKS = "ninefix/Hooks";
    private static final String STACK = "net/minecraft/item/ItemStack";
    private static final String INV = "net/minecraft/inventory/InventoryCrafting";
    private static final String WORLD = "net/minecraft/world/World";
    private static final String RECIPE = "net/minecraft/item/crafting/IRecipe";
    private static final String MATCHES = "(L" + INV + ";L" + WORLD + ";)Z";

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null) {
            return null;
        }
        if (Config.FAST_WORKBENCH && "net.minecraft.item.crafting.CraftingManager".equals(transformedName)) {
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    if (m.name.equals("func_82787_a") && m.desc.equals("(L" + INV + ";L" + WORLD + ";)L" + STACK + ";")) {
                        return recordMatches(m) + cacheFirst(m, "craft", "L" + STACK + ";", STACK);
                    }
                    if (m.name.equals("func_180303_b") && m.desc.equals("(L" + INV + ";L" + WORLD + ";)[L" + STACK + ";")) {
                        return recordMatches(m) + cacheFirst(m, "remaining", "[L" + STACK + ";", "[L" + STACK + ";");
                    }
                    return 0;
                }
            }, 4);
        }
        if (Config.FAST_FURNACE && "net.minecraft.item.crafting.FurnaceRecipes".equals(transformedName)) {
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    return m.name.equals("func_151395_a") && m.desc.equals("(L" + STACK + ";)L" + STACK + ";")
                            ? smeltCache(m) : 0;
                }
            }, 2);
        }
        return bytes;
    }

    private interface Patcher {
        int apply(MethodNode m);
    }

    /** Leaves the class untouched unless at least {@code expected} sites were found: another mod changed it. */
    private static byte[] patch(byte[] bytes, String className, Patcher patcher, int expected) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.EXPAND_FRAMES);
        int sites = 0;
        for (Object m : node.methods) {
            sites += patcher.apply((MethodNode) m);
        }
        if (sites < expected) {
            NineFix.LOG.warn("{}: found {} of {} patch sites, left unchanged", className, sites, expected);
            return bytes;
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        NineFix.LOG.info("patched {} ({} sites)", className, sites);
        return writer.toByteArray();
    }

    private static int recordMatches(MethodNode m) {
        int sites = 0;
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() == INVOKEINTERFACE) {
                MethodInsnNode call = (MethodInsnNode) insn;
                if (call.owner.equals(RECIPE) && call.name.equals("func_77569_a") && call.desc.equals(MATCHES)) {
                    m.instructions.set(call, new MethodInsnNode(INVOKESTATIC, HOOKS, "matches",
                            "(L" + RECIPE + ";L" + INV + ";L" + WORLD + ";)Z", false));
                    sites++;
                    break;
                }
            }
        }
        return sites;
    }

    /** Prepends: {@code result = Hooks.hook(inv, world); if (result != null) return result;} */
    private static int cacheFirst(MethodNode m, String hook, String returnDesc, String returnFrameType) {
        LabelNode miss = new LabelNode();
        InsnList code = new InsnList();
        code.add(new VarInsnNode(ALOAD, 1));
        code.add(new VarInsnNode(ALOAD, 2));
        code.add(new MethodInsnNode(INVOKESTATIC, HOOKS, hook, "(L" + INV + ";L" + WORLD + ";)" + returnDesc, false));
        code.add(new InsnNode(DUP));
        code.add(new JumpInsnNode(IFNULL, miss));
        code.add(new InsnNode(ARETURN));
        code.add(miss);
        code.add(new FrameNode(F_NEW, 3, new Object[] {"net/minecraft/item/crafting/CraftingManager", INV, WORLD},
                1, new Object[] {returnFrameType}));
        code.add(new InsnNode(POP));
        m.instructions.insert(code);
        return 1;
    }

    /** Prepends the cache lookup and passes every result through Hooks.smeltStore before it is returned. */
    private static int smeltCache(MethodNode m) {
        List<AbstractInsnNode> returns = new ArrayList<AbstractInsnNode>();
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() == ARETURN) {
                returns.add(insn);
            }
        }
        for (AbstractInsnNode ret : returns) {
            InsnList store = new InsnList();
            store.add(new VarInsnNode(ALOAD, 1));
            store.add(new MethodInsnNode(INVOKESTATIC, HOOKS, "smeltStore",
                    "(L" + STACK + ";L" + STACK + ";)L" + STACK + ";", false));
            m.instructions.insertBefore(ret, store);
        }
        LabelNode miss = new LabelNode();
        InsnList code = new InsnList();
        code.add(new VarInsnNode(ALOAD, 0));
        code.add(new VarInsnNode(ALOAD, 1));
        code.add(new MethodInsnNode(INVOKESTATIC, HOOKS, "smeltLookup",
                "(Lnet/minecraft/item/crafting/FurnaceRecipes;L" + STACK + ";)Ljava/lang/Object;", false));
        code.add(new InsnNode(DUP));
        code.add(new FieldInsnNode(GETSTATIC, HOOKS, "MISS", "Ljava/lang/Object;"));
        code.add(new JumpInsnNode(IF_ACMPEQ, miss));
        code.add(new TypeInsnNode(CHECKCAST, STACK));
        code.add(new InsnNode(ARETURN));
        code.add(miss);
        code.add(new FrameNode(F_NEW, 2, new Object[] {"net/minecraft/item/crafting/FurnaceRecipes", STACK},
                1, new Object[] {"java/lang/Object"}));
        code.add(new InsnNode(POP));
        m.instructions.insert(code);
        return returns.isEmpty() ? 0 : 2;
    }
}
