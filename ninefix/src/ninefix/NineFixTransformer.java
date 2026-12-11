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
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.IntInsnNode;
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
        if (Config.ENCHANTMENT_LEVELS && "net.minecraft.enchantment.Enchantment".equals(transformedName)) {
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
        if (Config.POTION_LEVELS && "net.minecraft.item.ItemPotion".equals(transformedName)) {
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
            int expected = (Config.KEEP_SENT_MESSAGES ? 1 : 0) + (Config.CHAT_LINES != 100 ? 2 : 0);
            if (expected == 0) {
                return bytes;
            }
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    if (Config.KEEP_SENT_MESSAGES && m.name.equals("func_146231_a") && m.desc.equals("()V")) {
                        return keepSentMessages(m);
                    }
                    if (Config.CHAT_LINES != 100 && m.name.equals("func_146237_a")
                            && m.desc.equals("(L" + CHAT + ";IIZ)V")) {
                        int sites = 0;
                        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                            if (insn.getOpcode() == BIPUSH && ((IntInsnNode) insn).operand == 100) {
                                m.instructions.set(insn, new IntInsnNode(SIPUSH, Config.CHAT_LINES));
                                sites++;
                                break;
                            }
                        }
                        for (AbstractInsnNode insn = m.instructions.getLast(); insn != null; insn = insn.getPrevious()) {
                            if (insn.getOpcode() == BIPUSH && ((IntInsnNode) insn).operand == 100) {
                                m.instructions.set(insn, new IntInsnNode(SIPUSH, Config.CHAT_LINES));
                                sites++;
                                break;
                            }
                        }
                        return sites;
                    }
                    return 0;
                }
            }, expected);
        }
        if ("net.minecraft.client.renderer.InventoryEffectRenderer".equals(transformedName)) {
            int expected = (Config.NO_POTION_SHIFT ? 1 : 0) + (Config.POTION_LEVELS ? 1 : 0);
            if (expected == 0) {
                return bytes;
            }
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    if (Config.POTION_LEVELS && m.name.equals("func_147044_g") && m.desc.equals("()V")) {
                        return potionLevelInInventory(m);
                    }
                    if (!Config.NO_POTION_SHIFT || !m.name.equals("func_175378_g") || !m.desc.equals("()V")) {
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
        if (Config.XP_ORB_CLUMPING && "net.minecraft.entity.item.EntityXPOrb".equals(transformedName)) {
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
        if (Config.PING_NUMBERS && "net.minecraft.client.gui.GuiPlayerTabOverlay".equals(transformedName)) {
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
        if (Config.FAST_LANGUAGE_SWITCH && "net.minecraft.client.gui.GuiLanguage$List".equals(transformedName)) {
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
        if (Config.SMOOTH_SCROLLING && "net.minecraft.client.gui.GuiSlot".equals(transformedName)) {
            final String slot = "net/minecraft/client/gui/GuiSlot";
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    if (m.name.equals("func_148128_a") && m.desc.equals("(IIF)V")) {
                        InsnList code = new InsnList();
                        code.add(new VarInsnNode(ALOAD, 0));
                        code.add(new VarInsnNode(ALOAD, 0));
                        code.add(new VarInsnNode(ALOAD, 0));
                        code.add(new FieldInsnNode(GETFIELD, slot, "field_148169_q", "F"));
                        code.add(new MethodInsnNode(INVOKESTATIC, HOOKS, "scrollFrame", "(Ljava/lang/Object;F)F", false));
                        code.add(new FieldInsnNode(PUTFIELD, slot, "field_148169_q", "F"));
                        m.instructions.insert(code);
                        return 1;
                    }
                    if (m.name.equals("func_178039_p") && m.desc.equals("()V")) {
                        boolean afterWheel = false;
                        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                            if (isCall(insn, INVOKESTATIC, "org/lwjgl/input/Mouse", "getEventDWheel")) {
                                afterWheel = true;
                            } else if (afterWheel && insn.getOpcode() == PUTFIELD
                                    && ((FieldInsnNode) insn).name.equals("field_148169_q")) {
                                InsnList code = new InsnList();
                                code.add(new VarInsnNode(ALOAD, 0));
                                code.add(new InsnNode(SWAP));
                                code.add(new VarInsnNode(ALOAD, 0));
                                code.add(new FieldInsnNode(GETFIELD, slot, "field_148169_q", "F"));
                                code.add(new MethodInsnNode(INVOKESTATIC, HOOKS, "scrollWheel", "(Ljava/lang/Object;FF)F", false));
                                m.instructions.insertBefore(insn, code);
                                return 1;
                            }
                        }
                    }
                    return 0;
                }
            }, 2);
        }
        if (Config.NO_NIGHT_VISION_FLASH && "net.minecraft.client.renderer.EntityRenderer".equals(transformedName)) {
            return patch(bytes, transformedName, new Patcher() {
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
        if (Config.NO_PANORAMA_OVERLAY && "net.minecraft.client.gui.GuiMainMenu".equals(transformedName)) {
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
        if (Config.FAST_WORLD_LOADING && "net.minecraft.client.Minecraft".equals(transformedName)) {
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
        if ("net.minecraft.entity.EntityLivingBase".equals(transformedName)) {
            int expected = (Config.ENTITY_NAN ? 2 : 0) + (Config.HIDE_OWN_POTION_PARTICLES ? 1 : 0);
            if (expected == 0) {
                return bytes;
            }
            return patch(bytes, transformedName, new Patcher() {
                public int apply(MethodNode m) {
                    if (Config.HIDE_OWN_POTION_PARTICLES && m.name.equals("func_70679_bo") && m.desc.equals("()V")) {
                        int sites = 0;
                        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                            if (isCall(insn, INVOKEVIRTUAL, "net/minecraft/world/World", "func_175688_a")) {
                                m.instructions.insertBefore(insn, new VarInsnNode(ALOAD, 0));
                                MethodInsnNode hook = new MethodInsnNode(INVOKESTATIC, HOOKS, "potionParticle",
                                        "(Lnet/minecraft/world/World;Lnet/minecraft/util/EnumParticleTypes;DDDDDD[ILjava/lang/Object;)V", false);
                                m.instructions.set(insn, hook);
                                insn = hook;
                                sites++;
                            }
                        }
                        return sites;
                    }
                    if (!Config.ENTITY_NAN) {
                        return 0;
                    }
                    if (m.name.equals("func_70606_j") && m.desc.equals("(F)V")) {
                        return rejectNaN(m, 1, new Object[] {ENTITY, FLOAT}, new InsnNode(RETURN), null);
                    }
                    if (m.name.equals("func_70097_a") && m.desc.equals("(Lnet/minecraft/util/DamageSource;F)Z")) {
                        return rejectNaN(m, 2, new Object[] {ENTITY, "net/minecraft/util/DamageSource", FLOAT},
                                new InsnNode(IRETURN), new InsnNode(ICONST_0));
                    }
                    return 0;
                }
            }, expected);
        }
        return bytes;
    }

    private static final String ENTITY = "net/minecraft/entity/EntityLivingBase";
    private static final String CHAT = "net/minecraft/util/IChatComponent";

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
