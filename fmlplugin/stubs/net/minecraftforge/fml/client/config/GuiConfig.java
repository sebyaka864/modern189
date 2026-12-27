package net.minecraftforge.fml.client.config;

import java.util.List;

import net.minecraft.client.gui.GuiScreen;

/** Compile-only: the real class takes the SRG GuiScreen at runtime, the Forge jar declares it with the obfuscated name. */
public class GuiConfig extends GuiScreen {
    public GuiConfig(GuiScreen parent, List<IConfigElement> elements, String modID, boolean allRequireWorldRestart,
            boolean allRequireMcRestart, String title, String titleLine2) {
    }
}