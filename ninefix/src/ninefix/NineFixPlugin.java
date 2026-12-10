package ninefix;

import java.util.Map;

import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;

@IFMLLoadingPlugin.Name("NineFix")
@IFMLLoadingPlugin.MCVersion("1.8.9")
@IFMLLoadingPlugin.SortingIndex(1001)
@IFMLLoadingPlugin.TransformerExclusions("ninefix.")
public class NineFixPlugin implements IFMLLoadingPlugin {
    public NineFixPlugin() {
        Hooks.fixLocale();
    }

    @Override
    public String[] getASMTransformerClass() {
        return new String[] {"ninefix.NineFixTransformer"};
    }

    @Override
    public String getModContainerClass() {
        return "ninefix.NineFixContainer";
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
