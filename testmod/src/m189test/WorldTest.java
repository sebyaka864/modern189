package m189test;

import java.io.File;

import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Opens a fresh flat singleplayer world, waits for in-world tests (NineFix) to finish, then quits the game. */
public final class WorldTest {
    private int ticks, worldTicks;
    private boolean started, shiftDragDone, extrasDone, pvpDone = !PvpTest.present();
    private final ShiftDragTest shiftDrag = new ShiftDragTest();
    private final WorldExtrasTest extras = new WorldExtrasTest();
    private final PvpTest pvp = new PvpTest();

    static void register() {
        FMLCommonHandler.instance().bus().register(new WorldTest());
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        try {
            Class<?> mcClass = Class.forName("net.minecraft.client.Minecraft");
            Object mc = mcClass.getMethod("func_71410_x").invoke(null);
            if (!started && ++ticks == 10) {
                started = true;
                File saves = new File((File) mcClass.getField("field_71412_D").get(mc), "saves/m189test-world");
                delete(saves);
                Class<?> gameType = Class.forName("net.minecraft.world.WorldSettings$GameType");
                Class<?> worldType = Class.forName("net.minecraft.world.WorldType");
                Class<?> settingsClass = Class.forName("net.minecraft.world.WorldSettings");
                Object settings = settingsClass.getConstructor(long.class, gameType, boolean.class, boolean.class, worldType)
                        .newInstance(189L, gameType.getMethod("func_77146_a", int.class).invoke(null, 0), false, false,
                                worldType.getField("field_77138_c").get(null));
                long start = System.nanoTime();
                mcClass.getMethod("func_71371_a", String.class, String.class, settingsClass)
                        .invoke(mc, "m189test-world", "m189test-world", settings);
                System.out.println("[m189test] world started in " + (System.nanoTime() - start) / 1000000 + " ms");
                return;
            }
            if (!started || mcClass.getField("field_71439_g").get(mc) == null) {
                return;
            }
            worldTicks++;
            boolean ninefix = System.getProperty("ninefix.selftest") != null;
            boolean othersDone = worldTicks >= 600 || !ninefix && worldTicks >= 40 || System.getProperty("ninefix.worldtest.done") != null;
            if (othersDone && !shiftDragDone) {
                try {
                    shiftDragDone = shiftDrag.tick(mc);
                } catch (Throwable t) {
                    shiftDragDone = true;
                    System.out.println("[m189test] RESULT shift-drag FAIL " + t);
                    t.printStackTrace();
                }
                return;
            }
            if (othersDone && !extrasDone) {
                try {
                    extrasDone = extras.tick(mc);
                } catch (Throwable t) {
                    extrasDone = true;
                    System.out.println("[m189test] RESULT world-extras FAIL " + t);
                    t.printStackTrace();
                }
                return;
            }
            if (othersDone && !pvpDone) {
                try {
                    pvpDone = pvp.tick(mc);
                } catch (Throwable t) {
                    pvpDone = true;
                    System.out.println("[m189test] RESULT pvp FAIL " + t);
                    t.printStackTrace();
                }
                return;
            }
            if (othersDone) {
                FMLCommonHandler.instance().bus().unregister(this);
                System.out.println("[m189test] RESULT world PASS " + worldTicks + " ticks in a singleplayer world");
                mcClass.getMethod("func_71400_g").invoke(mc);
            }
        } catch (Throwable t) {
            FMLCommonHandler.instance().bus().unregister(this);
            System.out.println("[m189test] RESULT world FAIL " + t);
            t.printStackTrace();
        }
    }

    private static void delete(File file) {
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                delete(child);
            }
        }
        file.delete();
    }
}