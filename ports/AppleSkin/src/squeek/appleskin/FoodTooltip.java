package squeek.appleskin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

/** A box under a food's tooltip, or above it at the bottom of the screen: a row of hunger and one of saturation. */
public class FoodTooltip {
    private static final int BACKGROUND = 0xF0100010;
    private final Minecraft mc = Minecraft.getMinecraft();

    @SubscribeEvent
    public void draw(RenderTooltipEvent.PostText event) {
        GuiScreen screen = mc.currentScreen;
        Food food = Food.of(event.getStack());
        if (screen == null || food == null || food.hunger <= 0 || SkinConfig.tooltips == SkinConfig.Tooltips.NEVER
                || SkinConfig.tooltips == SkinConfig.Tooltips.WITH_SHIFT && !GuiScreen.isShiftKeyDown()) {
            return;
        }
        float saturation = Math.abs(food.saturation);
        int shanks = (food.hunger + 1) / 2;
        int drops = Math.max(1, (int) Math.ceil(saturation / 2));
        // More than a whole bar is one picture and a number.
        String manyShanks = shanks > 10 ? shanks + "x " : "";
        String manyDrops = drops > 10 ? drops + "x " : "";
        shanks = manyShanks.isEmpty() ? shanks : 1;
        drops = manyDrops.isEmpty() ? drops : 1;
        int width = 3 + Math.max(shanks * 9 + mc.fontRendererObj.getStringWidth(manyShanks) * 3 / 4, drops * 6 + mc.fontRendererObj.getStringWidth(manyDrops) * 3 / 4);

        int bottom = event.getY() + event.getHeight() + 4;
        boolean below = bottom + 23 < screen.height;
        int top = below ? bottom : event.getY() - 23;
        int right = Math.max(event.getX() + event.getWidth() + 1, width + 2);
        int left = right - width;

        GlStateManager.disableRescaleNormal();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        Gui.drawRect(left - 1, top, right + 1, top + 19, BACKGROUND);
        Gui.drawRect(left, below ? top + 19 : top - 1, right, below ? top + 20 : top, BACKGROUND);

        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        bind(Gui.icons);
        int x = right - 2;
        for (int i = 0; i < shanks; i++) {
            x -= 9;
            screen.drawTexturedModalRect(x, top + 1, 16, 27, 9, 9);
            screen.drawTexturedModalRect(x, top + 1, manyShanks.isEmpty() && i * 2 + 1 == food.hunger ? 61 : 52, 27, 9, 9);
        }
        number(manyShanks, x, top + 3);
        bind(HungerBar.ICONS);
        x = right - 2;
        for (int i = 0; i < drops; i++) {
            x -= 6;
            int quarter = Food.quarter(saturation / 2 - i);
            GlStateManager.color(1, 1, 1, quarter < 0 ? 0.5f : 1);
            screen.drawTexturedModalRect(x, top + 11, quarter < 0 ? 28 : quarter * 7, food.saturation >= 0 ? 27 : 34, 7, 7);
        }
        number(manyDrops, x, top + 12);

        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.disableBlend();
        GlStateManager.enableLighting();
        GlStateManager.enableDepth();
        RenderHelper.enableStandardItemLighting();
        GlStateManager.enableRescaleNormal();
    }

    private void bind(ResourceLocation texture) {
        mc.getTextureManager().bindTexture(texture);
        GlStateManager.color(1, 1, 1, 1);
    }

    /** In small letters, ending at `right`. */
    private void number(String text, int right, int y) {
        if (!text.isEmpty()) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(right, y, 0);
            GlStateManager.scale(0.75f, 0.75f, 1);
            mc.fontRendererObj.drawStringWithShadow(text, -mc.fontRendererObj.getStringWidth(text) + 2, 0, 0xFFDDDDDD);
            GlStateManager.popMatrix();
        }
    }
}
