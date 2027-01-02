package squeek.appleskin;

import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.util.FoodStats;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.GuiIngameForge;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

/** Saturation, exhaustion and the food in hand, on the hunger bar; and the line in F3. */
public class HungerBar {
    static final ResourceLocation ICONS = new ResourceLocation(AppleSkin.MODID, "textures/icons.png");
    private final Minecraft mc = Minecraft.getMinecraft();
    private int right;
    private int top;
    private long heldSince;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void before(RenderGameOverlayEvent.Pre event) {
        if (event.type != RenderGameOverlayEvent.ElementType.FOOD) {
            return;
        }
        right = event.resolution.getScaledWidth() / 2 + 91;
        top = event.resolution.getScaledHeight() - GuiIngameForge.right_height;
        int width = (int) (Math.min(1, mc.thePlayer.getFoodStats().foodExhaustionLevel / Food.MAX_EXHAUSTION) * 81);
        if (SkinConfig.exhaustion && width > 0) {
            begin(ICONS, 0.75f);
            mc.ingameGUI.drawTexturedModalRect(right - width, top, 81 - width, 18, width, 9);
            end();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void after(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.FOOD) {
            return;
        }
        EntityPlayer player = mc.thePlayer;
        FoodStats stats = player.getFoodStats();
        if (SkinConfig.saturation) {
            begin(ICONS, 1);
            saturation(0, stats.getSaturationLevel());
        }
        ItemStack held = player.getHeldItem();
        Food food = SkinConfig.heldFood ? Food.of(held) : null;
        if (food != null && Food.canEat(player, held)) {
            long now = Minecraft.getSystemTime();
            if (heldSince == 0) {
                heldSince = now;
            }
            float alpha = blink(now - heldSince);
            begin(Gui.icons, alpha);
            hunger(stats.getFoodLevel(), food.hungerAfter(stats), player.isPotionActive(Potion.hunger));
            if (SkinConfig.saturation) {
                begin(ICONS, alpha);
                saturation(stats.getSaturationLevel(), food.saturationAfter(stats));
            }
        } else {
            heldSince = 0;
        }
        end();
    }

    @SubscribeEvent
    public void debug(RenderGameOverlayEvent.Text event) {
        if (SkinConfig.debugScreen && mc.gameSettings.showDebugInfo) {
            FoodStats stats = mc.thePlayer.getFoodStats();
            event.left.add(String.format(Locale.ROOT, "Hunger: %d, saturation: %.1f, exhaustion: %.1f/%.0f", stats.getFoodLevel(), stats.getSaturationLevel(),
                    stats.foodExhaustionLevel, Food.MAX_EXHAUSTION));
        }
    }

    /** From 0 to 1 and back in 1.4 seconds, with a rest at both ends. */
    static float blink(long time) {
        return MathHelper.clamp_float(0.5f - (float) Math.cos(time % 1400 * 2 * Math.PI / 1400), 0, 1);
    }

    private void saturation(float from, float to) {
        for (int i = (int) from / 2; i * 2 < to; i++) {
            mc.ingameGUI.drawTexturedModalRect(right - i * 8 - 9, top, Food.quarter(to / 2 - i) * 9, 0, 9, 9);
        }
    }

    private void hunger(int from, int to, boolean poisoned) {
        for (int i = from / 2; i * 2 < to; i++) {
            int x = right - i * 8 - 9;
            mc.ingameGUI.drawTexturedModalRect(x, top, poisoned ? 133 : 16, 27, 9, 9);
            mc.ingameGUI.drawTexturedModalRect(x, top, (poisoned ? 88 : 52) + (i * 2 + 1 == to ? 9 : 0), 27, 9, 9);
        }
    }

    private void begin(ResourceLocation texture, float alpha) {
        mc.getTextureManager().bindTexture(texture);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.color(1, 1, 1, alpha);
    }

    /** As the game has it between two parts of the HUD. */
    private void end() {
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.disableBlend();
        mc.getTextureManager().bindTexture(Gui.icons);
    }
}
