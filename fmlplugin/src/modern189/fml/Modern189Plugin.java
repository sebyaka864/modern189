package modern189.fml;

import java.util.Map;

import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;

/**
 * Loaded by FML through -Dfml.coreMods.load (set by dev.modern189.boot.Boot), so modern189 shows up in the
 * mod list the way Cleanroom does. {@link FixesTransformer} fixes Minecraft's classes by their SRG names, so it sorts after
 * FML's deobfuscation (1000) and after the usual coremods (1001); every other patch stays in the agent.
 */
@IFMLLoadingPlugin.Name("modern189")
@IFMLLoadingPlugin.MCVersion("1.8.9")
@IFMLLoadingPlugin.SortingIndex(1002)
@IFMLLoadingPlugin.TransformerExclusions("modern189.fml.Fixes")
public class Modern189Plugin implements IFMLLoadingPlugin {
    public Modern189Plugin() {
        FixesHooks.fixLocale();
    }

    @Override
    public String[] getASMTransformerClass() {
        return new String[] {"modern189.fml.FixesTransformer"};
    }

    @Override
    public String getModContainerClass() {
        return "modern189.fml.Modern189Container";
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {
    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
