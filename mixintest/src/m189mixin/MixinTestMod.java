package m189mixin;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * Mixin 0.7 smoke test: a mod that shades Mixin and starts it through MixinTweaker, the way
 * 1.8.9 client mods do. MixinTarget rewrites Target.hello(); the result goes to the log.
 */
@Mod(modid = "m189mixin", name = "modern189 mixin test", version = "1")
public class MixinTestMod {
    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        try {
            String got = new Target().hello();
            System.out.println("[m189test] RESULT mixin " + ("mixin".equals(got) ? "PASS" : "FAIL got=" + got));
        } catch (Throwable t) {
            System.out.println("[m189test] RESULT mixin FAIL " + t);
            t.printStackTrace();
        }
    }
}
