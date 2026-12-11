package m189pvp.hud;

import m189pvp.TextHud;
import net.minecraft.client.Minecraft;

public final class FpsHud extends TextHud {
    public FpsHud() {
        super("fps", "FPS", "Frames per second", true, 0.0f, 0.0f);
    }

    @Override
    protected String text(boolean editing) {
        return Minecraft.getDebugFPS() + " FPS";
    }
}
