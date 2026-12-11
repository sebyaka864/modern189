package modern189.fml;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import org.lwjgl.legacy.Modern189Config;

/**
 * The F3 text costs a lot of frames in 1.8.9: every frame it is drawn again, letter by letter. Here it is drawn into a
 * texture at most 20 times a second, and every frame shows that texture with a single quad. The lines themselves are
 * still collected every frame, after every mod has added its own, so nothing is missing; values are at most 50 ms old.
 * Without framebuffers (an old GPU, or a setting that turns them off) the game draws the text as before.
 */
public class FastDebugText {
    static volatile boolean enabled = Modern189Config.get("fastDebugScreen", true);
    private static final long REFRESH_NANOS = 50000000L;

    /** Read by tests: how often the text was drawn into the texture, and how many frames showed it. */
    static volatile int renders, frames;

    private boolean unavailable;
    private Object minecraft, framebuffer, font;
    private int width, height, scaledWidth, scaledHeight;
    private long lastRender;
    private List<String> lastLeft = new ArrayList<String>(), lastRight = new ArrayList<String>();

    private Field showDebug, settings, displayWidth, displayHeight, fontHeight, resolution;
    private Field textureWidth, textureHeight, fbWidth, fbHeight;
    private Method framebuffersOn, mainFramebuffer, resize, clear, bind, bindTexture, unbindTexture;
    private Method drawRect, drawString, stringWidth, scaledW, scaledH;
    private Method enableBlend, disableBlend, blendFunc, color;
    private Method tessellator, worldRenderer, begin, pos, tex, endVertex, draw;
    private Object positionTex;

    private void init() throws ReflectiveOperationException {
        Class<?> mc = Class.forName("net.minecraft.client.Minecraft");
        minecraft = mc.getMethod("func_71410_x").invoke(null);
        settings = mc.getField("field_71474_y");
        showDebug = Class.forName("net.minecraft.client.settings.GameSettings").getField("field_74330_P");
        displayWidth = mc.getField("field_71443_c");
        displayHeight = mc.getField("field_71440_d");
        mainFramebuffer = mc.getMethod("func_147110_a");
        font = mc.getField("field_71466_p").get(minecraft);
        Class<?> fontClass = Class.forName("net.minecraft.client.gui.FontRenderer");
        fontHeight = fontClass.getField("field_78288_b");
        drawString = fontClass.getMethod("func_78276_b", String.class, int.class, int.class, int.class);
        stringWidth = fontClass.getMethod("func_78256_a", String.class);
        drawRect = Class.forName("net.minecraft.client.gui.Gui").getMethod("func_73734_a", int.class, int.class, int.class,
                int.class, int.class);
        resolution = RenderGameOverlayEvent.class.getField("resolution");
        Class<?> scaled = Class.forName("net.minecraft.client.gui.ScaledResolution");
        scaledW = scaled.getMethod("func_78326_a");
        scaledH = scaled.getMethod("func_78328_b");
        framebuffersOn = Class.forName("net.minecraft.client.renderer.OpenGlHelper").getMethod("func_148822_b");
        Class<?> fb = Class.forName("net.minecraft.client.shader.Framebuffer");
        resize = fb.getMethod("func_147613_a", int.class, int.class);
        clear = fb.getMethod("func_147614_f");
        bind = fb.getMethod("func_147610_a", boolean.class);
        bindTexture = fb.getMethod("func_147612_c");
        unbindTexture = fb.getMethod("func_147606_d");
        textureWidth = fb.getField("field_147622_a");
        textureHeight = fb.getField("field_147620_b");
        fbWidth = fb.getField("field_147621_c");
        fbHeight = fb.getField("field_147618_d");
        Class<?> gl = Class.forName("net.minecraft.client.renderer.GlStateManager");
        enableBlend = gl.getMethod("func_179147_l");
        disableBlend = gl.getMethod("func_179084_k");
        blendFunc = gl.getMethod("func_179120_a", int.class, int.class, int.class, int.class);
        color = gl.getMethod("func_179131_c", float.class, float.class, float.class, float.class);
        Class<?> tess = Class.forName("net.minecraft.client.renderer.Tessellator");
        tessellator = tess.getMethod("func_178181_a");
        worldRenderer = tess.getMethod("func_178180_c");
        draw = tess.getMethod("func_78381_a");
        Class<?> wr = Class.forName("net.minecraft.client.renderer.WorldRenderer");
        Class<?> format = Class.forName("net.minecraft.client.renderer.vertex.VertexFormat");
        begin = wr.getMethod("func_181668_a", int.class, format);
        pos = wr.getMethod("func_181662_b", double.class, double.class, double.class);
        tex = wr.getMethod("func_181673_a", double.class, double.class);
        endVertex = wr.getMethod("func_181675_d");
        positionTex = Class.forName("net.minecraft.client.renderer.vertex.DefaultVertexFormats").getField("field_181707_g").get(null);
    }

    /** Last, after every other mod: the lines are final, and Forge's own drawing is cancelled for this frame. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onText(RenderGameOverlayEvent.Text event) {
        if (!enabled || unavailable) {
            return;
        }
        try {
            if (minecraft == null) {
                init();
            }
            if (!showDebug.getBoolean(settings.get(minecraft)) || !(Boolean) framebuffersOn.invoke(null)) {
                return;
            }
            Object res = resolution.get(event);
            int w = displayWidth.getInt(minecraft), h = displayHeight.getInt(minecraft);
            int sw = (Integer) scaledW.invoke(res), sh = (Integer) scaledH.invoke(res);
            long now = System.nanoTime();
            boolean changed = !event.left.equals(lastLeft) || !event.right.equals(lastRight);
            if (framebuffer == null || w != width || h != height || sw != scaledWidth || sh != scaledHeight
                    || changed && now - lastRender >= REFRESH_NANOS) {
                if (framebuffer == null) {
                    Class<?> fb = Class.forName("net.minecraft.client.shader.Framebuffer");
                    framebuffer = fb.getConstructor(int.class, int.class, boolean.class).newInstance(w, h, false);
                    fb.getMethod("func_147604_a", float.class, float.class, float.class, float.class)
                            .invoke(framebuffer, 0f, 0f, 0f, 0f);
                } else if (w != width || h != height) {
                    resize.invoke(framebuffer, w, h);
                }
                width = w;
                height = h;
                scaledWidth = sw;
                scaledHeight = sh;
                render(event.left, event.right, sw);
                lastLeft = new ArrayList<String>(event.left);
                lastRight = new ArrayList<String>(event.right);
                lastRender = now;
                renders++;
            }
            show(sw, sh);
            frames++;
            event.setCanceled(true);
        } catch (ReflectiveOperationException e) {
            unavailable = true;
            System.out.println("[modern189] fast F3 text off: " + e);
        } catch (RuntimeException e) {
            unavailable = true;
            System.out.println("[modern189] fast F3 text off: " + e);
        }
    }

    /** Forge's own drawing of the lines (GuiIngameForge.renderHUDText), into the texture instead of the screen. */
    private void render(List<String> left, List<String> right, int screenWidth) throws ReflectiveOperationException {
        clear.invoke(framebuffer);
        bind.invoke(framebuffer, true);
        int lineHeight = fontHeight.getInt(font);
        int top = 2;
        for (String msg : left) {
            if (msg == null) {
                continue;
            }
            drawRect.invoke(null, 1, top - 1, 2 + (Integer) stringWidth.invoke(font, msg) + 1, top + lineHeight - 1, -1873784752);
            drawString.invoke(font, msg, 2, top, 14737632);
            top += lineHeight;
        }
        top = 2;
        for (String msg : right) {
            if (msg == null) {
                continue;
            }
            int w = (Integer) stringWidth.invoke(font, msg);
            int x = screenWidth - 2 - w;
            drawRect.invoke(null, x - 1, top - 1, x + w + 1, top + lineHeight - 1, -1873784752);
            drawString.invoke(font, msg, x, top, 14737632);
            top += lineHeight;
        }
        bind.invoke(mainFramebuffer.invoke(minecraft), true);
    }

    /** The texture holds colours already multiplied by their alpha (the text's grey boxes), so it blends with ONE. */
    private void show(int w, int h) throws ReflectiveOperationException {
        float u = (float) fbWidth.getInt(framebuffer) / textureWidth.getInt(framebuffer);
        float v = (float) fbHeight.getInt(framebuffer) / textureHeight.getInt(framebuffer);
        enableBlend.invoke(null);
        blendFunc.invoke(null, 1, 771, 1, 771);
        color.invoke(null, 1f, 1f, 1f, 1f);
        bindTexture.invoke(framebuffer);
        Object t = tessellator.invoke(null);
        Object r = worldRenderer.invoke(t);
        begin.invoke(r, 7, positionTex);
        vertex(r, 0, h, 0, 0);
        vertex(r, w, h, u, 0);
        vertex(r, w, 0, u, v);
        vertex(r, 0, 0, 0, v);
        draw.invoke(t);
        unbindTexture.invoke(framebuffer);
        blendFunc.invoke(null, 770, 771, 1, 0);
        disableBlend.invoke(null);
    }

    private void vertex(Object r, double x, double y, double u, double v) throws ReflectiveOperationException {
        tex.invoke(pos.invoke(r, x, y, 0.0), u, v);
        endVertex.invoke(r);
    }
}
