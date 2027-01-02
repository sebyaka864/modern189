package m189test;

import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import modern189.fml.FixesHooks;

/**
 * Runs once {@link WorldTest} has opened a world: the fixes that only act in one, checked against what really happens
 * there. Sets the system property m189test.fixes.done when finished.
 */
public final class FixesWorldTest {
    private static final int ORBS = 10, ORB_XP = 5;

    private int ticks;
    private boolean tabDrawn;
    private Object mc;
    private Class<?> mcClass;
    private Object settings;
    private double[] orbSpot;
    private final AtomicReference<String> orbResult = new AtomicReference<String>();

    static void register() {
        FixesWorldTest test = new FixesWorldTest();
        FMLCommonHandler.instance().bus().register(test);
        MinecraftForge.EVENT_BUS.register(test);
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        try {
            if (mc == null) {
                mcClass = Class.forName("net.minecraft.client.Minecraft");
                mc = mcClass.getMethod("func_71410_x").invoke(null);
                settings = mcClass.getField("field_71474_y").get(mc);
            }
            if (mcClass.getField("field_71439_g").get(mc) == null || mcClass.getField("field_71441_e").get(mc) == null) {
                return;
            }
            ticks++;
            if (ticks == 20) {
                start();
            } else if (ticks == 120) {
                countOrbs();
            } else if (ticks == 180) {
                finish();
            }
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT world FAIL " + t);
            t.printStackTrace();
            done();
        }
    }

    @SubscribeEvent
    public void overlay(RenderGameOverlayEvent.Post event) {
        if (tabDrawn || ticks < 20 || event.type != RenderGameOverlayEvent.ElementType.ALL) {
            return;
        }
        tabDrawn = true;
        try {
            Object ingame = mcClass.getField("field_71456_v").get(mc);
            Object tab = ingame.getClass().getMethod("func_175181_h").invoke(ingame);
            Object world = mcClass.getField("field_71441_e").get(mc);
            Object scoreboard = world.getClass().getMethod("func_96441_U").invoke(world);
            for (Method m : tab.getClass().getMethods()) {
                if (m.getName().equals("func_175249_a") && m.getParameterTypes().length == 3) {
                    m.invoke(tab, 400, scoreboard, null);
                }
            }
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT ping-numbers FAIL " + t);
            t.printStackTrace();
        }
    }

    private void start() throws ReflectiveOperationException {
        final Object server = mcClass.getMethod("func_71401_C").invoke(mc);
        final Object world = server.getClass().getMethod("func_71218_a", int.class).invoke(server, 0);
        final Object player = ((List<?>) field(world, "field_73010_i")).get(0);
        double x = (Double) field(player, "field_70165_t") + 30, y = (Double) field(player, "field_70163_u"),
                z = (Double) field(player, "field_70161_v");
        orbSpot = new double[] {x, y, z};
        final double[] spot = orbSpot;
        schedule(server, new Runnable() {
            public void run() {
                try {
                    Class<?> orbClass = Class.forName("net.minecraft.entity.item.EntityXPOrb");
                    Class<?> worldClass = Class.forName("net.minecraft.world.World");
                    Method spawn = worldClass.getMethod("func_72838_d", Class.forName("net.minecraft.entity.Entity"));
                    for (int i = 0; i < ORBS; i++) {
                        Object orb = orbClass.getConstructor(worldClass, double.class, double.class, double.class, int.class)
                                .newInstance(world, spot[0], spot[1], spot[2], ORB_XP);
                        spawn.invoke(world, orb);
                    }
                } catch (Throwable t) {
                    orbResult.set("FAIL spawn " + t);
                    t.printStackTrace();
                }
            }
        });
        potionTooltip();
        if (!Boolean.getBoolean("m189test.officialForge")) {
            spectatorSkin();
            FMLCommonHandler.instance().bus().register(new BoatTest());
            deletedTexture();
            final int[] at = {(int) Math.floor(x) - 27, (int) Math.floor(y), (int) Math.floor(z) + 3};
            schedule(server, new Runnable() {
                public void run() {
                    try {
                        Object beacon = Class.forName("net.minecraft.init.Blocks").getField("field_150461_bJ").get(null);
                        world.getClass().getMethod("func_175656_a", Class.forName("net.minecraft.util.BlockPos"), Class.forName("net.minecraft.block.state.IBlockState"))
                                .invoke(world, Class.forName("net.minecraft.util.BlockPos").getConstructor(int.class, int.class, int.class).newInstance(at[0], at[1], at[2]),
                                        beacon.getClass().getMethod("func_176223_P").invoke(beacon));
                    } catch (Throwable t) {
                        t.printStackTrace(); // the count below is 0 then
                    }
                }
            });
        }
    }

    /** A deleted texture is forgotten: its number soon belongs to another one. */
    private void deletedTexture() {
        try {
            Object textures = mcClass.getMethod("func_110434_K").invoke(mc);
            Class<?> dynamic = Class.forName("net.minecraft.client.renderer.texture.DynamicTexture");
            Object at = textures.getClass().getMethod("func_110578_a", String.class, dynamic)
                    .invoke(textures, "m189test", dynamic.getConstructor(int.class, int.class).newInstance(4, 4));
            java.util.Map<?, ?> all = (java.util.Map<?, ?>) field(textures, "field_110585_a");
            boolean there = all.containsKey(at);
            textures.getClass().getMethod("func_147645_c", at.getClass()).invoke(textures, at);
            System.out.println("[m189test] RESULT deleted-texture " + (there && !all.containsKey(at) ? "PASS" : "FAIL") + " known before " + there + ", after " + all.containsKey(at));
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT deleted-texture FAIL " + t);
            t.printStackTrace();
        }
    }

    /** A beacon is in the list of those seen from everywhere, and no longer in its section's too: it was drawn twice. */
    private void beaconOnce() {
        try {
            Object global = field(mc, "field_71438_f");
            int everywhere = 0, sections = 0;
            for (Object tile : (java.util.Collection<?>) field(global, "field_181024_n")) {
                everywhere += tile.getClass().getSimpleName().equals("TileEntityBeacon") ? 1 : 0;
            }
            for (Object section : (Object[]) field(field(global, "field_175008_n"), "field_178164_f")) {
                Object compiled = section.getClass().getMethod("func_178571_g").invoke(section);
                for (Object tile : (List<?>) compiled.getClass().getMethod("func_178485_b").invoke(compiled)) {
                    sections += tile.getClass().getSimpleName().equals("TileEntityBeacon") ? 1 : 0;
                }
            }
            System.out.println("[m189test] RESULT beacon-once " + (everywhere == 1 && sections == 0 ? "PASS" : "FAIL") + " in the world's list " + everywhere + ", in sections " + sections);
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT beacon-once FAIL " + t);
            t.printStackTrace();
        }
    }

    /** The spectator menu shows the skin from the player list. */
    private void spectatorSkin() {
        try {
            Object player = mcClass.getField("field_71439_g").get(mc);
            Object profile = player.getClass().getMethod("func_146103_bH").invoke(player);
            Object net = mcClass.getMethod("func_147114_u").invoke(mc);
            Object info = net.getClass().getMethod("func_175102_a", java.util.UUID.class).invoke(net, profile.getClass().getMethod("getId").invoke(profile));
            Object skin = info.getClass().getMethod("func_178837_g").invoke(info);
            Object textures = mcClass.getMethod("func_110434_K").invoke(mc);
            Object texture = textures.getClass().getMethod("func_110581_b", skin.getClass()).invoke(textures, skin);
            Object entry = Class.forName("net.minecraft.client.gui.spectator.PlayerMenuObject").getConstructor(profile.getClass()).newInstance(profile);
            entry.getClass().getMethod("func_178663_a", float.class, int.class).invoke(entry, 1f, 255);
            int bound = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL11.GL_TEXTURE_BINDING_2D);
            int wanted = (Integer) texture.getClass().getMethod("func_110552_b").invoke(texture);
            System.out.println("[m189test] RESULT spectator-skin " + (bound == wanted ? "PASS " : "FAIL ") + skin + " is texture " + wanted + ", drawn with " + bound);
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT spectator-skin FAIL " + t);
            t.printStackTrace();
        }
    }

    /** For one frame the player sits in a boat: the hunger bar stays. */
    public final class BoatTest {
        private Object boat;

        @SubscribeEvent
        public void frame(TickEvent.RenderTickEvent event) {
            try {
                Object player = mcClass.getField("field_71439_g").get(mc);
                java.lang.reflect.Field riding = Class.forName("net.minecraft.entity.Entity").getField("field_70154_o");
                if (event.phase == TickEvent.Phase.START) {
                    boat = Class.forName("net.minecraft.entity.item.EntityBoat").getConstructor(Class.forName("net.minecraft.world.World"))
                            .newInstance(mcClass.getField("field_71441_e").get(mc));
                    riding.set(player, boat);
                } else if (boat != null) {
                    boolean food = Class.forName("net.minecraftforge.client.GuiIngameForge").getField("renderFood").getBoolean(null);
                    System.out.println("[m189test] RESULT hunger-in-a-boat " + (food && riding.get(player) == boat ? "PASS" : "FAIL") + " shown " + food);
                    riding.set(player, null);
                    FMLCommonHandler.instance().bus().unregister(this);
                }
            } catch (Throwable t) {
                System.out.println("[m189test] RESULT hunger-in-a-boat FAIL " + t);
                FMLCommonHandler.instance().bus().unregister(this);
            }
        }
    }

    private void countOrbs() throws ReflectiveOperationException {
        final Object server = mcClass.getMethod("func_71401_C").invoke(mc);
        final Object world = server.getClass().getMethod("func_71218_a", int.class).invoke(server, 0);
        schedule(server, new Runnable() {
            public void run() {
                try {
                    int count = 0, xp = 0;
                    for (Object entity : (List<?>) field(world, "field_72996_f")) {
                        if (entity.getClass().getName().equals("net.minecraft.entity.item.EntityXPOrb")
                                && !(Boolean) field(entity, "field_70128_L")
                                && Math.abs((Double) field(entity, "field_70165_t") - orbSpot[0]) < 8
                                && Math.abs((Double) field(entity, "field_70161_v") - orbSpot[2]) < 8) {
                            count++;
                            xp += (Integer) field(entity, "field_70530_e");
                        }
                    }
                    // Spawned orbs scatter at random; now and then two or three groups end up more than 4 blocks apart.
                    boolean ok = count >= 1 && count <= 3 && xp == ORBS * ORB_XP;
                    orbResult.compareAndSet(null, (ok ? "PASS " : "FAIL ") + ORBS + " orbs of " + ORB_XP + " XP -> " + count
                            + " orb(s), " + xp + " XP");
                } catch (Throwable t) {
                    orbResult.compareAndSet(null, "FAIL count " + t);
                }
            }
        });
    }

    private void finish() throws ReflectiveOperationException {
        System.out.println("[m189test] RESULT xp-clumping " + orbResult.get());
        boolean ping = tabDrawn && FixesHooks.pingsDrawn > 0;
        System.out.println("[m189test] RESULT ping-numbers " + (ping ? "PASS" : "FAIL") + " tab list drawn: " + tabDrawn
                + ", ping numbers drawn: " + FixesHooks.pingsDrawn);
        if (!Boolean.getBoolean("m189test.officialForge")) {
            beaconOnce();
        }
        done();
    }

    private void potionTooltip() {
        try {
            Class<?> stackClass = Class.forName("net.minecraft.item.ItemStack");
            Class<?> itemClass = Class.forName("net.minecraft.item.Item");
            Object potion = Class.forName("net.minecraft.init.Items").getField("field_151068_bn").get(null);
            Object stack = stackClass.getConstructor(itemClass, int.class, int.class).newInstance(potion, 1, 8194);
            Class<?> tag = Class.forName("net.minecraft.nbt.NBTTagCompound");
            Object nbt = Class.forName("net.minecraft.nbt.JsonToNBT").getMethod("func_180713_a", String.class)
                    .invoke(null, "{CustomPotionEffects:[{Id:1b,Amplifier:5b,Duration:600}]}");
            stackClass.getMethod("func_77982_d", tag).invoke(stack, nbt);
            Object player = mcClass.getField("field_71439_g").get(mc);
            List<?> lines = (List<?>) stackClass.getMethod("func_82840_a", Class.forName("net.minecraft.entity.player.EntityPlayer"),
                    boolean.class).invoke(stack, player, false);
            String text = String.valueOf(lines.size() > 1 ? lines.get(1) : lines);
            boolean ok = text.contains(" VI") && !text.contains("potency");
            System.out.println("[m189test] RESULT potion-tooltip " + (ok ? "PASS" : "FAIL") + " Speed amplifier 5: \""
                    + text.replaceAll("\u00a7.", "") + "\"");
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT potion-tooltip FAIL " + t);
            t.printStackTrace();
        }
    }

    private static void schedule(Object server, Runnable task) throws ReflectiveOperationException {
        Class.forName("net.minecraft.server.MinecraftServer").getMethod("func_152344_a", Runnable.class).invoke(server, task);
    }

    private static Object field(Object target, String name) throws ReflectiveOperationException {
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
            try {
                java.lang.reflect.Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (NoSuchFieldException e) {
            }
        }
        throw new NoSuchFieldException(name);
    }

    private void done() {
        FMLCommonHandler.instance().bus().unregister(this);
        MinecraftForge.EVENT_BUS.unregister(this);
        System.setProperty("m189test.fixes.done", "true");
    }
}