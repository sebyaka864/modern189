package modern189.candela.core;

import java.util.Map;

import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;

/** Sorts after Corvid (1001) and modern189 (1002): what is put last at the start of a method runs first. */
@IFMLLoadingPlugin.Name("Candela")
@IFMLLoadingPlugin.MCVersion("1.8.9")
@IFMLLoadingPlugin.SortingIndex(1003)
@IFMLLoadingPlugin.TransformerExclusions("modern189.candela.core.")
public class CandelaPlugin implements IFMLLoadingPlugin {
    @Override
    public String[] getASMTransformerClass() {
        return new String[] {"modern189.candela.core.LightTransformer"};
    }

    @Override
    public String getModContainerClass() {
        return null;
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
