package modern189.fml;

import java.util.Map;

import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;

/**
 * Loaded by FML through -Dfml.coreMods.load (set by dev.modern189.boot.Boot), so modern189 shows up in the
 * mod list the way Cleanroom does. It transforms nothing; bytecode patching stays in the agent.
 */
@IFMLLoadingPlugin.Name("modern189")
@IFMLLoadingPlugin.MCVersion("1.8.9")
@IFMLLoadingPlugin.SortingIndex(Integer.MIN_VALUE)
public class Modern189Plugin implements IFMLLoadingPlugin {
    @Override
    public String[] getASMTransformerClass() {
        return new String[0];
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
