package modern189.fml;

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
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

import org.lwjgl.legacy.Modern189Config;

import net.minecraft.launchwrapper.IClassTransformer;
import net.minecraft.launchwrapper.Launch;

/**
 * Fixes in Minecraft's own classes. Runs after FML's deobfuscation
 * ({@link Modern189Plugin}'s sorting index), so the classes it sees use SRG names.
 */
public class FixesTransformer implements IClassTransformer, Opcodes {
    // Seen on the screen, and could be switched off until 1.0.19: what was chosen in config/modern189.properties stays.
    private static final boolean NO_POTION_SHIFT = Modern189Config.get("noPotionShift", true);
    private static final boolean NO_NIGHT_VISION_FLASH = Modern189Config.get("noNightVisionFlash", true);
    private static final boolean PING_NUMBERS = Modern189Config.get("pingNumbers", true);
    private static final boolean NO_PANORAMA_OVERLAY = Modern189Config.get("noPanoramaOverlay", true);

    private static final String HOOKS = "modern189/fml/FixesHooks";
    private static final String STACK = "net/minecraft/item/ItemStack";
    private static final String INV = "net/minecraft/inventory/InventoryCrafting";
    private static final String WORLD = "net/minecraft/world/World";
    private static final String RECIPE = "net/minecraft/item/crafting/IRecipe";
    private static final String MATCHES = "(L" + INV + ";L" + WORLD + ";)Z";

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes != null && transformedName.startsWith("texFix.")) {
            return texFix(bytes, transformedName);
        }
        if (bytes != null && transformedName.startsWith(DRAWERS.replace('/', '.'))) {
            return storageDrawers(bytes, transformedName);
        }
        if (bytes == null || !transformedName.startsWith("net.minecraft.") || oldNineFix()) {
            return bytes;
        }
        // These two are replaced by OptiFine, so a change in Forge itself would be lost next to it.
        if ("net.minecraft.client.renderer.chunk.VisGraph".equals(transformedName)) {
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    if (!m.name.equals("func_178604_a") || !m.desc.equals("(I)Ljava/util/Set;")) {
                        return 0;
                    }
                    InsnList code = new InsnList();
                    code.add(new VarInsnNode(ALOAD, 0));
                    code.add(new FieldInsnNode(GETFIELD, "net/minecraft/client/renderer/chunk/VisGraph", "field_178612_d", "Ljava/util/BitSet;"));
                    code.add(new VarInsnNode(ILOAD, 1));
                    code.add(new MethodInsnNode(INVOKESTATIC, HOOKS, "sidesReached", "(Ljava/util/BitSet;I)Ljava/util/Set;", false));
                    code.add(new InsnNode(ARETURN));
                    return replaceBody(m, code);
                }
            }, 1);
        }
        if ("net.minecraft.client.resources.AbstractResourcePack".equals(transformedName)) {
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    String place = "net/minecraft/util/ResourceLocation";
                    if (!m.name.equals("func_110592_c") || !m.desc.equals("(L" + place + ";)Ljava/lang/String;")) {
                        return 0;
                    }
                    InsnList code = new InsnList();
                    code.add(new VarInsnNode(ALOAD, 0));
                    code.add(new MethodInsnNode(INVOKEVIRTUAL, place, "func_110624_b", "()Ljava/lang/String;", false));
                    code.add(new VarInsnNode(ALOAD, 0));
                    code.add(new MethodInsnNode(INVOKEVIRTUAL, place, "func_110623_a", "()Ljava/lang/String;", false));
                    code.add(new MethodInsnNode(INVOKESTATIC, HOOKS, "assetName", "(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;", false));
                    code.add(new InsnNode(ARETURN));
                    return replaceBody(m, code);
                }
            }, 1);
        }
        if ("net.minecraft.item.crafting.CraftingManager".equals(transformedName)) {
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
        if ("net.minecraft.item.crafting.FurnaceRecipes".equals(transformedName)) {
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    return m.name.equals("func_151395_a") && m.desc.equals("(L" + STACK + ";)L" + STACK + ";")
                            ? smeltCache(m) : 0;
                }
            }, 2);
        }
        if ("net.minecraft.enchantment.Enchantment".equals(transformedName)) {
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    if (!m.name.equals("func_77316_c") || !m.desc.equals("(I)Ljava/lang/String;")) {
                        return 0;
                    }
                    int sites = 0;
                    for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                        if (isCall(insn, INVOKESTATIC, "net/minecraft/util/StatCollector", "func_74838_a")) {
                            m.instructions.insert(insn, new MethodInsnNode(INVOKESTATIC, HOOKS, "enchantmentLevel",
                                    "(Ljava/lang/String;)Ljava/lang/String;", false));
                            sites++;
                        }
                    }
                    return sites;
                }
            }, 1);
        }
        if ("net.minecraft.item.ItemPotion".equals(transformedName)) {
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    if (!m.name.equals("func_77624_a")) {
                        return 0;
                    }
                    int sites = 0;
                    for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                        if (isCall(insn, INVOKESTATIC, "net/minecraft/util/StatCollector", "func_74838_a")) {
                            m.instructions.insert(insn, new MethodInsnNode(INVOKESTATIC, HOOKS, "enchantmentLevel",
                                    "(Ljava/lang/String;)Ljava/lang/String;", false));
                            sites++;
                        }
                    }
                    return sites > 0 ? 1 : 0;
                }
            }, 1);
        }
        if ("net.minecraft.client.gui.GuiNewChat".equals(transformedName)) {
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    return m.name.equals("func_146231_a") && m.desc.equals("()V") ? keepSentMessages(m) : 0;
                }
            }, 1);
        }
        if ("net.minecraft.client.renderer.InventoryEffectRenderer".equals(transformedName)) {
            bytes = patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    return m.name.equals("func_147044_g") && m.desc.equals("()V") ? potionLevelInInventory(m) : 0;
                }
            }, 1);
            return !NO_POTION_SHIFT ? bytes : patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    if (!m.name.equals("func_175378_g") || !m.desc.equals("()V")) {
                        return 0;
                    }
                    String owner = "net/minecraft/client/renderer/InventoryEffectRenderer";
                    int sites = 0;
                    for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                        if (insn.getOpcode() == RETURN) {
                            InsnList code = new InsnList();
                            code.add(new VarInsnNode(ALOAD, 0));
                            code.add(new VarInsnNode(ALOAD, 0));
                            code.add(new FieldInsnNode(GETFIELD, owner, "field_147003_i", "I"));
                            code.add(new VarInsnNode(ALOAD, 0));
                            code.add(new FieldInsnNode(GETFIELD, owner, "field_146294_l", "I"));
                            code.add(new VarInsnNode(ALOAD, 0));
                            code.add(new FieldInsnNode(GETFIELD, owner, "field_146999_f", "I"));
                            code.add(new MethodInsnNode(INVOKESTATIC, HOOKS, "inventoryLeft", "(III)I", false));
                            code.add(new FieldInsnNode(PUTFIELD, owner, "field_147003_i", "I"));
                            m.instructions.insertBefore(insn, code);
                            sites++;
                        }
                    }
                    return sites;
                }
            }, 1);
        }
        if ("net.minecraft.entity.item.EntityXPOrb".equals(transformedName)) {
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    if (!m.name.equals("func_70071_h_") || !m.desc.equals("()V")) {
                        return 0;
                    }
                    InsnList code = new InsnList();
                    code.add(new VarInsnNode(ALOAD, 0));
                    code.add(new MethodInsnNode(INVOKESTATIC, HOOKS, "clumpXp", "(Lnet/minecraft/entity/item/EntityXPOrb;)V", false));
                    m.instructions.insert(code);
                    return 1;
                }
            }, 1);
        }
        if (PING_NUMBERS && "net.minecraft.client.gui.GuiPlayerTabOverlay".equals(transformedName)) {
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    if (m.name.equals("func_175249_a")) {
                        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                            if (insn.getOpcode() == BIPUSH && ((IntInsnNode) insn).operand == 13) {
                                m.instructions.insert(insn, new MethodInsnNode(INVOKESTATIC, HOOKS, "pingColumn", "(I)I", false));
                                return 1;
                            }
                        }
                        return 0;
                    }
                    String player = "net/minecraft/client/network/NetworkPlayerInfo";
                    if (m.name.equals("func_175245_a") && m.desc.equals("(IIIL" + player + ";)V")) {
                        LabelNode vanilla = new LabelNode();
                        InsnList code = new InsnList();
                        code.add(new VarInsnNode(ILOAD, 1));
                        code.add(new VarInsnNode(ILOAD, 2));
                        code.add(new VarInsnNode(ILOAD, 3));
                        code.add(new VarInsnNode(ALOAD, 4));
                        code.add(new MethodInsnNode(INVOKESTATIC, HOOKS, "drawPing", "(IIIL" + player + ";)Z", false));
                        code.add(new JumpInsnNode(IFEQ, vanilla));
                        code.add(new InsnNode(RETURN));
                        code.add(vanilla);
                        code.add(new FrameNode(F_NEW, 5, new Object[] {"net/minecraft/client/gui/GuiPlayerTabOverlay",
                                INTEGER, INTEGER, INTEGER, player}, 0, new Object[0]));
                        m.instructions.insert(code);
                        return 1;
                    }
                    return 0;
                }
            }, 2);
        }
        if ("net.minecraft.client.gui.GuiLanguage$List".equals(transformedName)) {
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    if (!m.name.equals("func_148144_a") || !m.desc.equals("(IZII)V")) {
                        return 0;
                    }
                    for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                        if (isCall(insn, INVOKEVIRTUAL, "net/minecraft/client/Minecraft", "func_110436_a")) {
                            m.instructions.set(insn, new MethodInsnNode(INVOKESTATIC, HOOKS, "reloadLanguage",
                                    "(Ljava/lang/Object;)V", false));
                            return 1;
                        }
                    }
                    return 0;
                }
            }, 1);
        }
        if ("net.minecraft.client.renderer.EntityRenderer".equals(transformedName)) {
            bytes = patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    return m.name.equals("func_78467_g") && m.desc.equals("(F)V") ? straightCameraRays(m) : 0;
                }
            }, 1);
            return !NO_NIGHT_VISION_FLASH ? bytes : patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    if (!m.name.equals("func_180438_a") || !m.desc.equals("(L" + ENTITY + ";F)F")) {
                        return 0;
                    }
                    InsnList code = new InsnList();
                    code.add(new InsnNode(FCONST_1));
                    code.add(new InsnNode(FRETURN));
                    code.add(new FrameNode(F_NEW, 3, new Object[] {"net/minecraft/client/renderer/EntityRenderer", ENTITY, FLOAT}, 0, new Object[0]));
                    m.instructions.insert(code);
                    return 1;
                }
            }, 1);
        }
        if ("net.minecraft.client.gui.FontRenderer".equals(transformedName)) {
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    if (!m.name.equals("func_78280_d") || !m.desc.equals("(Ljava/lang/String;I)Ljava/lang/String;")) {
                        return 0;
                    }
                    for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                        if (insn instanceof MethodInsnNode && ((MethodInsnNode) insn).name.equals("func_78259_e")) {
                            InsnList code = new InsnList();
                            code.add(new VarInsnNode(ALOAD, 1));
                            code.add(new MethodInsnNode(INVOKESTATIC, HOOKS, "lineLength", "(ILjava/lang/String;)I", false));
                            m.instructions.insert(insn, code);
                            return 1;
                        }
                    }
                    return 0;
                }
            }, 1);
        }
        if (NO_PANORAMA_OVERLAY && "net.minecraft.client.gui.GuiMainMenu".equals(transformedName)) {
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    if (!m.name.equals("func_73863_a") || !m.desc.equals("(IIF)V")) {
                        return 0;
                    }
                    int sites = 0;
                    for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                        if (insn instanceof LdcInsnNode && (Integer.valueOf(0x80FFFFFF).equals(((LdcInsnNode) insn).cst)
                                || Integer.valueOf(0x80000000).equals(((LdcInsnNode) insn).cst))) {
                            InsnList clear = new InsnList();
                            clear.add(new InsnNode(POP));
                            clear.add(new InsnNode(ICONST_0));
                            m.instructions.insert(insn, clear);
                            sites++;
                        }
                    }
                    return sites;
                }
            }, 2);
        }
        if ("net.minecraft.client.Minecraft".equals(transformedName)) {
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    if (!m.name.equals("func_71353_a")
                            || !m.desc.equals("(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V")) {
                        return 0;
                    }
                    int sites = 0;
                    for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; ) {
                        AbstractInsnNode next = insn.getNext();
                        if (isCall(insn, INVOKESTATIC, "java/lang/System", "gc")) {
                            m.instructions.remove(insn);
                            sites++;
                        }
                        insn = next;
                    }
                    return sites;
                }
            }, 1);
        }
        if ("net.minecraft.network.PacketThreadUtil$1".equals(transformedName)) {
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                        if (isCall(insn, INVOKEINTERFACE, "net/minecraft/network/Packet", "func_148833_a")) {
                            m.instructions.set(insn, new MethodInsnNode(INVOKESTATIC, HOOKS, "process",
                                    "(Lnet/minecraft/network/Packet;Lnet/minecraft/network/INetHandler;)V", false));
                            return 1;
                        }
                    }
                    return 0;
                }
            }, 1);
        }
        if ("net.minecraft.client.renderer.texture.TextureUtil".equals(transformedName)) {
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    return m.name.equals("func_110993_a") && m.desc.equals("(Ljava/awt/image/BufferedImage;IIZZ)V")
                            ? pixelsOfItsSize(m) : m.name.equals("<clinit>") ? noKeptPixels(m) : 0;
                }
            }, 1);
        }
        if ("net.minecraft.entity.EntityLivingBase".equals(transformedName)) {
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    if (m.name.equals("func_70606_j") && m.desc.equals("(F)V")) {
                        return rejectNaN(m, 1, new Object[] {ENTITY, FLOAT}, new InsnNode(RETURN), null);
                    }
                    if (m.name.equals("func_70097_a") && m.desc.equals("(Lnet/minecraft/util/DamageSource;F)Z")) {
                        return rejectNaN(m, 2, new Object[] {ENTITY, "net/minecraft/util/DamageSource", FLOAT},
                                new InsnNode(IRETURN), new InsnNode(ICONST_0));
                    }
                    return 0;
                }
            }, 2);
        }
        return bytes;
    }

    private static Boolean oldNineFix;

    /** These fixes were a mod of their own; where its jar is still in mods/, they would be applied twice. */
    private static boolean oldNineFix() {
        if (oldNineFix == null) {
            oldNineFix = Launch.classLoader.getResource("ninefix/NineFixPlugin.class") != null;
            if (oldNineFix) {
                System.out.println("[modern189] an old NineFix jar is in mods: it applies the fixes modern189 now has, delete it");
            }
        }
        return oldNineFix;
    }

    private static final String ENTITY = "net/minecraft/entity/EntityLivingBase";

    /** After the effect name is stored, appends the level when the amplifier is past the IV that vanilla handles. */
    private static int potionLevelInInventory(MethodNode m) {
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (!isCall(insn, INVOKESTATIC, "net/minecraft/client/resources/I18n", "func_135052_a")
                    || insn.getNext().getOpcode() != ASTORE) {
                continue;
            }
            int name = ((VarInsnNode) insn.getNext()).var;
            for (AbstractInsnNode next = insn.getNext(); next != null; next = next.getNext()) {
                if (isCall(next, INVOKEVIRTUAL, "net/minecraft/potion/PotionEffect", "func_76458_c")
                        && next.getPrevious().getOpcode() == ALOAD) {
                    int effect = ((VarInsnNode) next.getPrevious()).var;
                    InsnList code = new InsnList();
                    code.add(new VarInsnNode(ALOAD, name));
                    code.add(new VarInsnNode(ALOAD, effect));
                    code.add(new MethodInsnNode(INVOKEVIRTUAL, "net/minecraft/potion/PotionEffect", "func_76458_c", "()I", false));
                    code.add(new MethodInsnNode(INVOKESTATIC, HOOKS, "potionLevel", "(Ljava/lang/String;I)Ljava/lang/String;", false));
                    code.add(new VarInsnNode(ASTORE, name));
                    m.instructions.insert(insn.getNext(), code);
                    return 1;
                }
            }
            return 0;
        }
        return 0;
    }

    /** The eight rays that keep the third person camera out of walls ended 0.1 to the side of where they should: x got z's offset too. */
    private static int straightCameraRays(MethodNode m) {
        int[] ray = {DSUB, FLOAD, F2D, DADD, FLOAD, F2D, DADD};
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            AbstractInsnNode at = insn;
            int i = 0;
            while (i < ray.length && at != null && at.getOpcode() == ray[i]) {
                at = at.getNext();
                i++;
            }
            if (i == ray.length) {
                for (int k = 0; k < 3; k++) {
                    m.instructions.remove(at.getPrevious());
                }
                return 1;
            }
        }
        return 0;
    }

    private static int keepSentMessages(MethodNode m) {
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            AbstractInsnNode next = insn.getNext();
            if (insn.getOpcode() == GETFIELD && ((FieldInsnNode) insn).name.equals("field_146248_g")
                    && next != null && isCall(next, INVOKEINTERFACE, "java/util/List", "clear")) {
                m.instructions.set(next, new InsnNode(POP));
                return 1;
            }
        }
        return 0;
    }

    private static boolean isCall(AbstractInsnNode insn, int opcode, String owner, String name) {
        return insn.getOpcode() == opcode && ((MethodInsnNode) insn).owner.equals(owner)
                && ((MethodInsnNode) insn).name.equals(name);
    }

    /** Prepends: {@code if (Float.isNaN(arg)) return [value];} */
    private static int rejectNaN(MethodNode m, int floatSlot, Object[] locals, AbstractInsnNode ret, AbstractInsnNode value) {
        LabelNode ok = new LabelNode();
        InsnList code = new InsnList();
        code.add(new VarInsnNode(FLOAD, floatSlot));
        code.add(new MethodInsnNode(INVOKESTATIC, "java/lang/Float", "isNaN", "(F)Z", false));
        code.add(new JumpInsnNode(IFEQ, ok));
        if (value != null) {
            code.add(value);
        }
        code.add(ret);
        code.add(ok);
        code.add(new FrameNode(F_NEW, locals.length, locals, 0, new Object[0]));
        m.instructions.insert(code);
        return 1;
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
            System.out.println("[modern189] " + className + ": found " + sites + " of " + expected + " places to fix, left unchanged");
            return bytes;
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static int replaceBody(MethodNode m, InsnList code) {
        m.instructions.clear();
        m.tryCatchBlocks.clear();
        if (m.localVariables != null) {
            m.localVariables.clear();
        }
        m.instructions.add(code);
        return 1;
    }

    /** The mod TexFix looks for pictures in "texures", so none came back: next to FoamFix, items in the hand had no sides. */
    private static byte[] texFix(byte[] bytes, String className) {
        if (className.equals("texFix.TextureFix")) {
            return patch(bytes, className, new Patcher() {
                public int apply(MethodNode m) {
                    int sites = 0;
                    for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                        if (insn instanceof LdcInsnNode && "texures".equals(((LdcInsnNode) insn).cst)) {
                            ((LdcInsnNode) insn).cst = "textures";
                            sites++;
                        }
                    }
                    return sites;
                }
            }, 1);
        }
        return !className.equals("texFix.FixList") ? bytes : patch(bytes, className, new Patcher() {
            public int apply(MethodNode m) {
                for (AbstractInsnNode insn = m.instructions.getFirst(); m.name.equals("reload") && insn != null; insn = insn.getNext()) {
                    if (isCall(insn, INVOKESTATIC, "texFix/TextureFix", "reloadTextureData")) {
                        String picture = "Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;";
                        InsnList code = new InsnList();
                        code.add(new VarInsnNode(ALOAD, 0));
                        code.add(new VarInsnNode(ALOAD, 0));
                        code.add(new FieldInsnNode(GETFIELD, "texFix/FixList", "sprite", picture));
                        code.add(new MethodInsnNode(INVOKESTATIC, HOOKS, "pixelsAgain", "(Ljava/util/List;" + picture + ")V", false));
                        m.instructions.insert(insn, code);
                        return 1;
                    }
                }
                return 0;
            }
        }, 1);
    }

    private static final String DRAWERS = "com/jaquadro/minecraft/storagedrawers/";

    /** Drew what is on the front of drawers turned away too, and made their part of the world again for every item counted. */
    private static byte[] storageDrawers(byte[] bytes, final String className) {
        final String tile = DRAWERS + "block/tile/TileEntityDrawers";
        if (className.endsWith(".client.renderer.TileEntityDrawersRenderer")) {
            return patch(bytes, className, new Patcher() {
                public int apply(MethodNode m) {
                    if (!m.desc.equals("(L" + tile + ";DDDFI)V")) { // Its name depends on how the jar was built.
                        return 0;
                    }
                    LabelNode draw = new LabelNode();
                    InsnList code = new InsnList();
                    code.add(new VarInsnNode(ALOAD, 1));
                    code.add(new JumpInsnNode(IFNULL, draw));
                    code.add(new VarInsnNode(ALOAD, 1));
                    code.add(new VarInsnNode(ALOAD, 1));
                    code.add(new MethodInsnNode(INVOKEVIRTUAL, tile, "getDirection", "()I", false));
                    code.add(new VarInsnNode(DLOAD, 2));
                    code.add(new VarInsnNode(DLOAD, 6));
                    code.add(new MethodInsnNode(INVOKESTATIC, HOOKS, "drawersTurnedAway", "(Lnet/minecraft/tileentity/TileEntity;IDD)Z", false));
                    code.add(new JumpInsnNode(IFEQ, draw));
                    code.add(new InsnNode(RETURN));
                    code.add(draw);
                    code.add(new FrameNode(F_NEW, 7, new Object[] {className.replace('.', '/'), tile, DOUBLE, DOUBLE, DOUBLE, FLOAT, INTEGER}, 0, new Object[0]));
                    m.instructions.insert(code);
                    return 1;
                }
            }, 1);
        }
        final boolean compacting = className.endsWith(".block.tile.TileEntityDrawersComp");
        if (!compacting && !className.equals(tile.replace('/', '.'))) {
            return bytes;
        }
        return patch(bytes, className, new Patcher() {
            public int apply(MethodNode m) {
                if (!m.name.equals(compacting ? "clientUpdateCount" : "clientUpdateCountAsync") || !m.desc.equals("(II)V")) {
                    return 0;
                }
                for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (isCall(insn, INVOKEVIRTUAL, WORLD, "func_175689_h")) {
                        m.instructions.insertBefore(insn, new VarInsnNode(ILOAD, 2));
                        m.instructions.set(insn, new MethodInsnNode(INVOKESTATIC, HOOKS, "drawersCounted",
                                "(L" + WORLD + ";Lnet/minecraft/util/BlockPos;I)V", false));
                        return 1;
                    }
                }
                return 0;
            }
        }, 1);
    }

    private static final int MOST_PIXELS = 4194304;
    private static final String OPTIFINE_PIXELS = "dataArray";

    /**
     * The pixels of a picture on their way to the graphics card pass through an array of 4194304, 16 MB: the game makes a new
     * one for each picture, OptiFine keeps one for good. Here it is as large as the picture, up to that many.
     */
    private static int pixelsOfItsSize(MethodNode m) {
        int width = -1, height = -1;
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (isCall(insn, INVOKEVIRTUAL, "java/awt/image/BufferedImage", "getWidth") && insn.getNext().getOpcode() == ISTORE) {
                width = ((VarInsnNode) insn.getNext()).var;
            } else if (isCall(insn, INVOKEVIRTUAL, "java/awt/image/BufferedImage", "getHeight") && insn.getNext().getOpcode() == ISTORE) {
                height = ((VarInsnNode) insn.getNext()).var;
            }
            boolean made = insn.getOpcode() == NEWARRAY && ((IntInsnNode) insn).operand == T_INT;
            boolean kept = insn.getOpcode() == GETSTATIC && ((FieldInsnNode) insn).name.equals(OPTIFINE_PIXELS);
            if (!made && !kept) {
                continue;
            }
            if (width < 0 || height < 0) {
                return 0;
            }
            InsnList code = new InsnList();
            code.add(new VarInsnNode(ILOAD, width));
            code.add(new VarInsnNode(ILOAD, height));
            code.add(new InsnNode(IMUL));
            if (kept) {
                code.add(new LdcInsnNode(MOST_PIXELS));
            }
            code.add(new MethodInsnNode(INVOKESTATIC, "java/lang/Math", "min", "(II)I", false));
            m.instructions.insertBefore(insn, code);
            if (kept) {
                m.instructions.set(insn, new IntInsnNode(NEWARRAY, T_INT));
            }
            return 1;
        }
        return 0;
    }

    /** OptiFine's array, which nothing reads any more. Not counted: the game alone has none. */
    private static int noKeptPixels(MethodNode m) {
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() == PUTSTATIC && ((FieldInsnNode) insn).name.equals(OPTIFINE_PIXELS)
                    && insn.getPrevious().getOpcode() == NEWARRAY && insn.getPrevious().getPrevious().getOpcode() == LDC) {
                m.instructions.remove(insn.getPrevious().getPrevious());
                m.instructions.remove(insn.getPrevious());
                m.instructions.remove(insn);
                break;
            }
        }
        return 0;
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
