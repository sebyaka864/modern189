package ninefix;

import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Runs once a world is loaded (the modern189 test mod opens one): the fixes that only act in a world, checked against
 * what really happens there. Sets the system property ninefix.worldtest.done when finished.
 */
public final class WorldTest {
    private static final int ORBS = 10, ORB_XP = 5;

    private int ticks;
    private boolean tabDrawn;
    private Object mc;
    private Class<?> mcClass;
    private Object settings;
    private int firstPersonHidden;
    private boolean viewChanged;
    private double[] orbSpot;
    private final AtomicReference<String> orbResult = new AtomicReference<String>();

    static void register() {
        WorldTest test = new WorldTest();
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
            if (ticks > 120 && ticks <= 180 && settings.getClass().getField("field_74320_O").getInt(settings) != 1) {
                viewChanged = true;
            }
            if (ticks == 20) {
                start();
            } else if (ticks == 120) {
                firstPersonHidden = Hooks.hiddenPotionParticles;
                setThirdPerson(1);
                Hooks.hiddenPotionParticles = 0;
                countOrbs();
            } else if (ticks == 180) {
                finish();
            }
        } catch (Throwable t) {
            System.out.println("[ninefix] RESULT world FAIL " + t);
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
            System.out.println("[ninefix] RESULT ping-numbers FAIL " + t);
            t.printStackTrace();
        }
    }

    private void start() throws ReflectiveOperationException {
        setThirdPerson(0);
        Hooks.hiddenPotionParticles = 0;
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
                    Class<?> effect = Class.forName("net.minecraft.potion.PotionEffect");
                    Class.forName("net.minecraft.entity.EntityLivingBase").getMethod("func_70690_d", effect)
                            .invoke(player, effect.getConstructor(int.class, int.class, int.class).newInstance(1, 1200, 0));
                } catch (Throwable t) {
                    orbResult.set("FAIL spawn " + t);
                    t.printStackTrace();
                }
            }
        });
        potionTooltip();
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
                    boolean ok = !Config.XP_ORB_CLUMPING || count >= 1 && count <= 3 && xp == ORBS * ORB_XP;
                    orbResult.compareAndSet(null, (ok ? "PASS " : "FAIL ") + ORBS + " orbs of " + ORB_XP + " XP -> " + count
                            + " orb(s), " + xp + " XP");
                } catch (Throwable t) {
                    orbResult.compareAndSet(null, "FAIL count " + t);
                }
            }
        });
    }

    private void finish() throws ReflectiveOperationException {
        int thirdPersonHidden = Hooks.hiddenPotionParticles;
        setThirdPerson(0);
        System.out.println("[ninefix] RESULT xp-clumping " + orbResult.get());
        boolean particles = !Config.HIDE_OWN_POTION_PARTICLES || firstPersonHidden > 0 && (thirdPersonHidden == 0 || viewChanged);
        System.out.println("[ninefix] RESULT own-potion-particles " + (particles ? "PASS" : "FAIL") + " with Speed: hidden "
                + firstPersonHidden + " in first person, " + thirdPersonHidden + " in third person"
                + (viewChanged ? " (the view left third person during the test, a key press?)" : ""));
        boolean ping = !Config.PING_NUMBERS || tabDrawn && Hooks.pingsDrawn > 0;
        System.out.println("[ninefix] RESULT ping-numbers " + (ping ? "PASS" : "FAIL") + " tab list drawn: " + tabDrawn
                + ", ping numbers drawn: " + Hooks.pingsDrawn);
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
            boolean ok = !Config.POTION_LEVELS || text.contains(" VI") && !text.contains("potency");
            System.out.println("[ninefix] RESULT potion-tooltip " + (ok ? "PASS" : "FAIL") + " Speed amplifier 5: \""
                    + text.replaceAll("\u00a7.", "") + "\"");
        } catch (Throwable t) {
            System.out.println("[ninefix] RESULT potion-tooltip FAIL " + t);
            t.printStackTrace();
        }
    }

    private void setThirdPerson(int view) throws ReflectiveOperationException {
        settings.getClass().getField("field_74320_O").setInt(settings, view);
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
                // superclass
            }
        }
        throw new NoSuchFieldException(name);
    }

    private void done() {
        FMLCommonHandler.instance().bus().unregister(this);
        MinecraftForge.EVENT_BUS.unregister(this);
        System.setProperty("ninefix.worldtest.done", "true");
    }
}