package com.buuz135.findme;

import java.awt.Rectangle;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.InventoryEffectRenderer;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetworkManager;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

/** On the client: the key, and the marks on what was found. */
public class Finder {
    static final KeyBinding KEY = new KeyBinding("key.findme.search", Keyboard.KEY_Y, "key.findme.category");
    static final Finder INSTANCE = new Finder();
    private static final int COLOUR = 0xCF9D15;
    private final Minecraft mc = Minecraft.getMinecraft();
    /** The connection to a server that has the mod. */
    private volatile NetworkManager server;
    private ItemStack pointed;
    private Rectangle tooltip;
    private GuiScreen askedFrom;
    private long askedAt;
    private ItemStack wanted;
    World world;
    List<BlockPos> found = new ArrayList<>();
    private long until;
    String said;
    private long saidUntil;

    /** A server names its channels when a player joins. One without this is never sent anything. */
    @SubscribeEvent
    public void channels(FMLNetworkEvent.CustomPacketRegistrationEvent<?> event) {
        if (event.side == Side.CLIENT && event.operation.equals("REGISTER") && event.registrations.contains(FindMe.MODID)) {
            server = event.manager;
        }
    }

    void tooltip(ItemStack stack, int x, int y, int width, int height) {
        pointed = stack;
        tooltip = new Rectangle(x, y, width, height);
    }

    @SubscribeEvent
    public void frame(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            pointed = null;
            tooltip = null;
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (world != null && (world != mc.theWorld || System.currentTimeMillis() > until)) {
            world = null;
            found = new ArrayList<>();
        }
        if (KEY.isPressed() && mc.currentScreen == null && mc.thePlayer != null) {
            ask(mc.thePlayer.getHeldItem());
        }
    }

    @SubscribeEvent
    public void key(GuiScreenEvent.KeyboardInputEvent.Post event) {
        if (Keyboard.getEventKeyState() && !Keyboard.isRepeatEvent() && KEY.getKeyCode() != 0 && Keyboard.getEventKey() == KEY.getKeyCode()
                && mc.thePlayer != null && mc.thePlayer.inventory.getItemStack() == null && !typing(event.gui)) {
            ask(pointed(event.gui));
        }
    }

    ItemStack pointed(GuiScreen screen) {
        Slot slot = screen instanceof GuiContainer ? ((GuiContainer) screen).theSlot : null;
        return slot != null && slot.getHasStack() ? slot.getStack() : pointed;
    }

    /** Whether the key is a letter for one of the screen's own text fields, as in an anvil or the creative search. */
    static boolean typing(GuiScreen screen) {
        for (Class<?> type = screen.getClass(); type != GuiScreen.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (GuiTextField.class.isAssignableFrom(field.getType())) {
                    try {
                        field.setAccessible(true);
                        GuiTextField text = (GuiTextField) field.get(screen);
                        if (text != null && text.isFocused() && text.getVisible()) {
                            return true;
                        }
                    } catch (IllegalAccessException e) {
                        throw new IllegalStateException(e);
                    }
                }
            }
        }
        return false;
    }

    private void ask(ItemStack stack) {
        long now = System.currentTimeMillis();
        if (stack == null || now - askedAt < 400) {
            return;
        }
        askedAt = now;
        if (server == null || server != mc.getNetHandler().getNetworkManager()) {
            say(I18n.format("findme.missing"));
            return;
        }
        wanted = stack.copy();
        wanted.stackSize = 1;
        askedFrom = mc.currentScreen;
        Messages.CHANNEL.sendToServer(new Messages.Ask(wanted));
    }

    void answered(Messages.Answer answer) {
        if (mc.thePlayer == null || wanted == null) {
            return;
        }
        found = answer.found;
        world = mc.theWorld;
        until = System.currentTimeMillis() + FindMeConfig.seconds * 1000L;
        if (found.isEmpty()) {
            say(I18n.format("findme.none", wanted.getDisplayName(), answer.radius));
            return;
        }
        if (askedFrom != null && mc.currentScreen == askedFrom) {
            mc.thePlayer.closeScreen();
        }
        say(I18n.format("findme.found", wanted.getDisplayName()));
    }

    /** Over the hotbar, or over the screen that is open. */
    private void say(String text) {
        said = text;
        saidUntil = mc.currentScreen == null ? 0 : System.currentTimeMillis() + 2500;
        if (mc.currentScreen == null) {
            mc.ingameGUI.setRecordPlaying(text, false);
        }
    }

    @SubscribeEvent
    public void drawChests(RenderWorldLastEvent event) {
        float left = (until - System.currentTimeMillis()) / 600f;
        if (found.isEmpty() || world != mc.theWorld || left <= 0) {
            return;
        }
        RenderManager view = mc.getRenderManager();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color((COLOUR >> 16) / 255f, (COLOUR >> 8 & 255) / 255f, (COLOUR & 255) / 255f, Math.min(1, left));
        GL11.glLineWidth(3);
        for (BlockPos pos : found) {
            Block block = world.getBlockState(pos).getBlock();
            if (block.getMaterial() != Material.air) {
                block.setBlockBoundsBasedOnState(world, pos);
                RenderGlobal.drawSelectionBoundingBox(block.getSelectedBoundingBox(world, pos).expand(0.002, 0.002, 0.002)
                        .offset(-view.viewerPosX, -view.viewerPosY, -view.viewerPosZ));
            }
        }
        GL11.glLineWidth(1);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.disableBlend();
        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();
        GlStateManager.enableTexture2D();
    }

    @SubscribeEvent
    public void drawScreen(GuiScreenEvent.DrawScreenEvent.Post event) {
        boolean speaks = System.currentTimeMillis() < saidUntil;
        GuiContainer container = event.gui instanceof GuiContainer ? (GuiContainer) event.gui : null;
        boolean marks = container != null && !(container instanceof InventoryEffectRenderer) && !found.isEmpty() && world == mc.theWorld;
        if (!speaks && !marks) {
            return;
        }
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        if (marks) {
            for (Slot slot : container.inventorySlots.inventorySlots) {
                int x = container.guiLeft + slot.xDisplayPosition, y = container.guiTop + slot.yDisplayPosition;
                // The tooltip is drawn by now.
                if (!(slot.inventory instanceof InventoryPlayer) && Search.same(slot.getStack(), wanted) && (tooltip == null || !tooltip.intersects(x, y, 16, 16))) {
                    Gui.drawRect(x, y, x + 16, y + 16, 0x70000000 | COLOUR);
                }
            }
        }
        if (speaks) {
            int y = container == null ? 8 : Math.max(2, container.guiTop - 12);
            mc.fontRendererObj.drawStringWithShadow(said, (event.gui.width - mc.fontRendererObj.getStringWidth(said)) / 2, y, 0xFFFFFF);
        }
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableDepth();
        if (container != null) {
            GlStateManager.enableLighting(); // As containers leave it.
        }
    }
}
