package net.minecraftforge.fml.client;

import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;

/** Compile-only, with SRG types in place of the obfuscated ones the Forge jar declares. */
public interface IModGuiFactory {
    void initialize(Minecraft minecraft);

    Class<? extends GuiScreen> mainConfigGuiClass();

    Set<RuntimeOptionCategoryElement> runtimeGuiCategories();

    RuntimeOptionGuiHandler getHandlerFor(RuntimeOptionCategoryElement element);

    class RuntimeOptionCategoryElement {
    }

    interface RuntimeOptionGuiHandler {
    }
}