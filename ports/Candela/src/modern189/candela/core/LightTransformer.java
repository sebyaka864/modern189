package modern189.candela.core;

import static org.objectweb.asm.Opcodes.*;

import java.util.Arrays;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** The places the game works light out from ask LightEngine first. The game's own code stays for worlds it leaves alone. */
public class LightTransformer implements IClassTransformer {
    private static final String ENGINE = "modern189/candela/LightEngine";

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null) {
            return null;
        }
        if (transformedName.equals("net.minecraft.world.World")) {
            return first(bytes, "func_180500_c", "checkLightFor", "(Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/BlockPos;)Z");
        }
        if (transformedName.equals("net.minecraft.world.chunk.Chunk")) {
            bytes = first(bytes, "func_76609_d", "updateSkylightNeighborHeight", "(IIII)V");
            bytes = first(bytes, "func_76615_h", "relightBlock", "(III)V");
            return sections(bytes);
        }
        return bytes;
    }

    /** `LightEngine.section(this, pos, state);` at the start of Chunk.setBlockState, and both ends of fillChunk. */
    private static byte[] sections(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        for (Object o : node.methods) {
            MethodNode m = (MethodNode) o;
            if (m.desc.equals("(Lnet/minecraft/util/BlockPos;Lnet/minecraft/block/state/IBlockState;)Lnet/minecraft/block/state/IBlockState;")
                    && (m.name.equals("func_177436_a") || m.name.equals("setBlockState"))) {
                InsnList first = new InsnList();
                for (int i = 0; i < 3; i++) {
                    first.add(new VarInsnNode(ALOAD, i));
                }
                first.add(new MethodInsnNode(INVOKESTATIC, ENGINE, "section",
                        "(L" + node.name + ";Lnet/minecraft/util/BlockPos;Lnet/minecraft/block/state/IBlockState;)V", false));
                m.instructions.insert(first);
            } else if (m.desc.equals("([BIZ)V") && (m.name.equals("func_177439_a") || m.name.equals("fillChunk"))) {
                for (AbstractInsnNode at : m.instructions.toArray()) {
                    if (at.getOpcode() == RETURN) {
                        InsnList last = new InsnList();
                        last.add(new VarInsnNode(ALOAD, 0));
                        last.add(new VarInsnNode(ILOAD, 2));
                        last.add(new VarInsnNode(ILOAD, 3));
                        last.add(new MethodInsnNode(INVOKESTATIC, ENGINE, "filled", "(L" + node.name + ";IZ)V", false));
                        m.instructions.insertBefore(at, last);
                    }
                }
                InsnList first = new InsnList();
                first.add(new VarInsnNode(ALOAD, 0));
                first.add(new MethodInsnNode(INVOKESTATIC, ENGINE, "filling", "(L" + node.name + ";)V", false));
                m.instructions.insert(first);
            }
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    /** `int done = LightEngine.name(this, ...); if (done >= 0) return done != 0;` at the start. */
    private static byte[] first(byte[] bytes, String srg, String name, String desc) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.EXPAND_FRAMES);
        for (Object o : node.methods) {
            MethodNode m = (MethodNode) o;
            if (!m.desc.equals(desc) || !m.name.equals(srg) && !m.name.equals(name)) {
                continue;
            }
            boolean nothing = desc.endsWith("V");
            InsnList first = new InsnList();
            LabelNode game = new LabelNode();
            Object[] locals = nothing ? new Object[desc.length() - 2]
                    : new Object[] {node.name, "net/minecraft/world/EnumSkyBlock", "net/minecraft/util/BlockPos"};
            if (nothing) {
                Arrays.fill(locals, INTEGER);
                locals[0] = node.name;
            }
            for (int i = 0; i < locals.length; i++) {
                first.add(new VarInsnNode(nothing && i > 0 ? ILOAD : ALOAD, i));
            }
            first.add(new MethodInsnNode(INVOKESTATIC, ENGINE, name,
                    "(L" + node.name + ";" + desc.substring(1, desc.length() - 1) + "I", false));
            first.add(new InsnNode(DUP));
            first.add(new JumpInsnNode(IFLT, game));
            if (nothing) {
                first.add(new InsnNode(POP));
                first.add(new InsnNode(RETURN));
            } else {
                first.add(new InsnNode(IRETURN));
            }
            first.add(game);
            first.add(new FrameNode(F_NEW, locals.length, locals, 1, new Object[] {INTEGER}));
            first.add(new InsnNode(POP));
            m.instructions.insert(first);
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            return writer.toByteArray();
        }
        System.out.println("[candela] " + node.name + " is not as expected, its light is left to the game");
        return bytes;
    }
}
