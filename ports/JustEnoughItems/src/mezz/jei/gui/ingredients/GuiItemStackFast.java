package mezz.jei.gui.ingredients;

import com.google.common.base.Joiner;
import mezz.jei.Internal;
import mezz.jei.config.Config;
import mezz.jei.config.Constants;
import mezz.jei.gui.TooltipRenderer;
import mezz.jei.util.ErrorUtil;
import mezz.jei.util.Log;
import mezz.jei.util.Translator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemModelMesher;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemTransformVec3f;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.IFlexibleBakedModel;
import net.minecraftforge.client.model.IPerspectiveAwareModel;
import net.minecraftforge.client.model.pipeline.LightUtil;
import org.apache.commons.lang3.tuple.Pair;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.vecmath.Matrix4f;
import java.awt.*;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

@SuppressWarnings("deprecation")
public class GuiItemStackFast {
	private static final ResourceLocation RES_ITEM_GLINT = new ResourceLocation("textures/misc/enchanted_item_glint.png");
	private static final int blacklistItemColor = Color.yellow.getRGB();
	private static final int blacklistWildColor = Color.red.getRGB();
	/** What crashed while it was drawn, by identity: the list hands out the same stacks again. */
	private static final Set<ItemStack> BROKEN = Collections.newSetFromMap(new IdentityHashMap<ItemStack, Boolean>());
	private static final Matrix4f NOT_MOVED = new Matrix4f(1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1);
	private static final double SIN_45 = Math.sqrt(0.5);
	private static final double COS_30 = Math.sqrt(0.75);
	private static final int blacklistModColor = Color.blue.getRGB();

	@Nonnull
	private final Rectangle area;
	private final int padding;
	private final ItemModelMesher itemModelMesher;

	@Nullable
	private ItemStack itemStack;
	/** So that the log gets a crash once, not in every frame. */
	@Nullable
	private ItemStack brokenTooltip;

	public GuiItemStackFast(int xPosition, int yPosition, int padding) {
		this.padding = padding;
		final int size = 16 + (2 * padding);
		this.area = new Rectangle(xPosition, yPosition, size, size);
		this.itemModelMesher = Minecraft.getMinecraft().getRenderItem().getItemModelMesher();
	}

	@Nonnull
	public Rectangle getArea() {
		return area;
	}

	public void setItemStack(@Nonnull ItemStack itemStack) {
		this.itemStack = BROKEN.contains(itemStack) ? null : itemStack;
	}

	@Nullable
	public ItemStack getItemStack() {
		return itemStack;
	}

	public void clear() {
		this.itemStack = null;
	}

	/** Leaves the item's place empty from now on, instead of closing the game. */
	void hide(@Nonnull Throwable crash) {
		Log.error("Caught a crash while drawing {}, hiding it", ErrorUtil.getItemStackInfo(itemStack), crash);
		BROKEN.add(itemStack);
		itemStack = null;
	}

	private void hideAlone(@Nonnull Throwable crash) {
		try {
			// It may have stopped in the middle of a draw, and the next one could not begin.
			Tessellator.getInstance().getWorldRenderer().finishDrawing();
		} catch (IllegalStateException ignored) {
			// it had not begun
		}
		hide(crash);
	}

	public boolean isMouseOver(int mouseX, int mouseY) {
		return (itemStack != null) && area.contains(mouseX, mouseY);
	}

	/** The turn and size all items of a batch share. */
	public static void setUpBatch(boolean gui3d) {
		if (gui3d) {
			GlStateManager.translate(0.0F, 0.0F, (100.0F + 50f) / -20f);
			GlStateManager.rotate(210.0F, 1.0F, 0.0F, 0.0F);
			GlStateManager.rotate(-135.0F, 0.0F, 1.0F, 0.0F);
		} else {
			GlStateManager.translate(0.0F, 0.0F, (100.0F + 50f) / -32f);
			GlStateManager.rotate(180.0F, 1.0F, 0.0F, 0.0F);
		}
		GlStateManager.scale(0.5F, 0.5F, 0.5F);
		GlStateManager.translate(-0.5F, -0.5F, -0.5F);
	}

	/**
	 * Adds the item to a batch set up with {@link #setUpBatch}, so that a page is one draw call and not hundreds.
	 *
	 * @return false for an item that needs a state of its own, and is for {@link #renderItemAndEffectIntoGUI}
	 */
	@SuppressWarnings("unchecked")
	public boolean addToBatch(@Nonnull WorldRenderer renderer, boolean gui3d) {
		if (itemStack == null) {
			return true;
		}
		IBakedModel model = itemModelMesher.getItemModel(itemStack);
		if (model.isGui3d() != gui3d || itemStack.hasEffect()) {
			return false;
		}
		if (model instanceof IPerspectiveAwareModel) {
			// Forge makes nearly all item models this kind, and most of them stay as they are in a gui.
			Pair<? extends IFlexibleBakedModel, Matrix4f> inGui = ((IPerspectiveAwareModel) model).handlePerspective(ItemCameraTransforms.TransformType.GUI);
			if (inGui.getRight() != null && !inGui.getRight().epsilonEquals(NOT_MOVED, 1e-5F)) {
				return false;
			}
			model = inGui.getLeft();
		} else if (model.getItemCameraTransforms().getTransform(ItemCameraTransforms.TransformType.GUI) != ItemTransformVec3f.DEFAULT) {
			return false;
		}

		// Where the item belongs on the screen, turned back by the batch's rotation.
		double x = area.x + padding + 8;
		double y = area.y + padding + 8;
		double z;
		if (gui3d) {
			double right = x / 10;
			double down = y / 10;
			double depth = down * 0.5;
			x = (depth - right) * SIN_45;
			y = -down * COS_30;
			z = (-depth - right) * SIN_45;
		} else {
			x = x / 16;
			y = -y / 16;
			z = 0;
		}

		for (EnumFacing enumfacing : EnumFacing.VALUES) {
			addQuads(renderer, model.getFaceQuads(enumfacing), x, y, z);
		}
		addQuads(renderer, model.getGeneralQuads(), x, y, z);
		return true;
	}

	private void addQuads(WorldRenderer renderer, List<BakedQuad> quads, double x, double y, double z) {
		for (int i = 0; i < quads.size(); i++) {
			BakedQuad quad = quads.get(i);
			LightUtil.renderQuadColor(renderer, quad, getColor(quad, -1, itemStack));
			renderer.putPosition(x, y, z);
		}
	}

	private static int getColor(BakedQuad quad, int color, @Nullable ItemStack stack) {
		if (color != -1 || stack == null || !quad.hasTintIndex()) {
			return color;
		}
		int tint = stack.getItem().getColorFromItemStack(stack, quad.getTintIndex());
		if (EntityRenderer.anaglyphEnable) {
			tint = TextureUtil.anaglyphColor(tint);
		}
		return tint | -16777216;
	}

	private void renderItemAndEffectIntoGUIUnguarded() {
		if (itemStack == null) {
			return;
		}

		IBakedModel bakedModel = itemModelMesher.getItemModel(itemStack);

		int x = area.x + padding + 8;
		int y = area.y + padding + 8;

		if (bakedModel.isGui3d()) {
			if (Config.isEditModeEnabled()) {
				GlStateManager.scale(1.0 / 20.0F, 1.0 / 20.0F, 1.0 / -20.0F);
				renderEditMode();
				GlStateManager.enableBlend();
				GlStateManager.scale(20.0F, 20.0F, -20.0F);
			}

			GlStateManager.translate(((float) x) / 20f, ((float) y) / 20f, (100.0F + 50f) / -20f);
			GlStateManager.rotate(210.0F, 1.0F, 0.0F, 0.0F);
			GlStateManager.rotate(-135.0F, 0.0F, 1.0F, 0.0F);
		} else {
			if (Config.isEditModeEnabled()) {
				GlStateManager.scale(1.0 / 32.0F, 1.0 / 32.0F, 1.0 / -32.0F);
				renderEditMode();
				GlStateManager.enableBlend();
				GlStateManager.scale(32.0F, 32.0F, -32.0F);
			}

			GlStateManager.translate(((float) x) / 32f, ((float) y) / 32f, (100.0F + 50f) / -32f);
			GlStateManager.rotate(180.0F, 1.0F, 0.0F, 0.0F);
		}

		bakedModel = net.minecraftforge.client.ForgeHooksClient.handleCameraTransforms(bakedModel, ItemCameraTransforms.TransformType.GUI);

		GlStateManager.scale(0.5F, 0.5F, 0.5F);
		GlStateManager.translate(-0.5F, -0.5F, -0.5F);

		renderModel(bakedModel, itemStack);

		if (itemStack.hasEffect()) {
			renderEffect(bakedModel);
		}
	}

	public void renderItemAndEffectIntoGUI() {
		GlStateManager.pushMatrix();
		try {
			renderItemAndEffectIntoGUIUnguarded();
		} catch (RuntimeException | LinkageError e) {
			hideAlone(e);
		} finally {
			GlStateManager.popMatrix();
		}
	}

	private void renderModel(IBakedModel model, ItemStack stack) {
		this.renderModel(model, -1, stack);
	}

	private void renderModel(IBakedModel model, int color, ItemStack stack) {
		Tessellator tessellator = Tessellator.getInstance();
		WorldRenderer worldrenderer = tessellator.getWorldRenderer();
		worldrenderer.begin(7, DefaultVertexFormats.ITEM);

		for (EnumFacing enumfacing : EnumFacing.VALUES) {
			this.renderQuads(worldrenderer, model.getFaceQuads(enumfacing), color, stack);
		}

		this.renderQuads(worldrenderer, model.getGeneralQuads(), color, stack);
		tessellator.draw();
	}

	private void renderQuads(WorldRenderer renderer, List quads, int color, ItemStack stack) {
		for (Object quad : quads) {
			BakedQuad bakedquad = (BakedQuad) quad;
			LightUtil.renderQuadColor(renderer, bakedquad, getColor(bakedquad, color, stack));
		}
	}

	private void renderEffect(IBakedModel model) {
		TextureManager textureManager = Minecraft.getMinecraft().getTextureManager();

		GlStateManager.depthMask(false);
		GlStateManager.depthFunc(514);
		GlStateManager.blendFunc(768, 1);
		textureManager.bindTexture(RES_ITEM_GLINT);
		GlStateManager.matrixMode(5890);

		GlStateManager.pushMatrix();
		GlStateManager.scale(8.0F, 8.0F, 8.0F);
		float f = (float) (Minecraft.getSystemTime() % 3000L) / 3000.0F / 8.0F;
		GlStateManager.translate(f, 0.0F, 0.0F);
		GlStateManager.rotate(-50.0F, 0.0F, 0.0F, 1.0F);
		this.renderModel(model, -8372020);
		GlStateManager.popMatrix();

		GlStateManager.pushMatrix();
		GlStateManager.scale(8.0F, 8.0F, 8.0F);
		float f1 = (float) (Minecraft.getSystemTime() % 4873L) / 4873.0F / 8.0F;
		GlStateManager.translate(-f1, 0.0F, 0.0F);
		GlStateManager.rotate(10.0F, 0.0F, 0.0F, 1.0F);
		this.renderModel(model, -8372020);
		GlStateManager.popMatrix();

		GlStateManager.matrixMode(5888);
		GlStateManager.blendFunc(770, 771);
		GlStateManager.depthFunc(515);
		GlStateManager.depthMask(true);
		textureManager.bindTexture(TextureMap.locationBlocksTexture);
	}

	private void renderModel(IBakedModel model, int color) {
		this.renderModel(model, color, null);
	}

	private void renderSlowUnguarded() {
		if (itemStack == null) {
			return;
		}
		if (Config.isEditModeEnabled()) {
			renderEditMode();
		}

		Minecraft minecraft = Minecraft.getMinecraft();
		RenderItem renderItem = minecraft.getRenderItem();
		renderItem.renderItemAndEffectIntoGUI(itemStack, area.x + padding, area.y + padding);
		GlStateManager.disableBlend();
	}

	public void renderSlow() {
		try {
			renderSlowUnguarded();
		} catch (RuntimeException | LinkageError e) {
			hideAlone(e);
		}
	}

	private void renderOverlayUnguarded(Minecraft minecraft) {
		if (itemStack == null) {
			return;
		}
		FontRenderer font = getFontRenderer(minecraft, itemStack);
		RenderItem renderItem = minecraft.getRenderItem();
		renderItem.renderItemOverlayIntoGUI(font, itemStack, area.x + padding, area.y + padding, null);
	}

	public void renderOverlay(Minecraft minecraft) {
		try {
			renderOverlayUnguarded(minecraft);
		} catch (RuntimeException | LinkageError e) {
			hideAlone(e);
		}
	}

	private void renderEditMode() {
		if (itemStack == null) {
			return;
		}

		if (Config.isItemOnConfigBlacklist(itemStack, Config.ItemBlacklistType.ITEM)) {
			GuiScreen.drawRect(area.x + padding, area.y + padding, area.x + 8 + padding, area.y + 16 + padding, blacklistItemColor);
		}
		if (Config.isItemOnConfigBlacklist(itemStack, Config.ItemBlacklistType.WILDCARD)) {
			GuiScreen.drawRect(area.x + 8 + padding, area.y + padding, area.x + 16 + padding, area.y + 16 + padding, blacklistWildColor);
		}
		if (Config.isItemOnConfigBlacklist(itemStack, Config.ItemBlacklistType.MOD_ID)) {
			GuiScreen.drawRect(area.x + padding, area.y + 8 + padding, area.x + 16 + padding, area.y + 16 + padding, blacklistModColor);
		}
	}

	@Nonnull
	public static FontRenderer getFontRenderer(@Nonnull Minecraft minecraft, @Nonnull ItemStack itemStack) {
		Item item = itemStack.getItem();
		FontRenderer fontRenderer = item.getFontRenderer(itemStack);
		if (fontRenderer == null) {
			fontRenderer = minecraft.fontRendererObj;
		}
		return fontRenderer;
	}

	public void drawHovered(Minecraft minecraft) {
		if (itemStack == null) {
			return;
		}

		renderSlow();
		renderOverlay(minecraft);

		GlStateManager.disableDepth();
		Gui.drawRect(area.x, area.y, area.x + area.width, area.y + area.height, 0x7FFFFFFF);
		GlStateManager.enableDepth();
	}

	public void drawTooltip(@Nonnull Minecraft minecraft, int mouseX, int mouseY) {
		if (itemStack == null) {
			return;
		}
		List<String> tooltip;
		try {
			tooltip = getTooltip(minecraft, itemStack);
		} catch (RuntimeException | LinkageError e) {
			if (itemStack != brokenTooltip) {
				brokenTooltip = itemStack;
				Log.error("Caught a crash in the tooltip of {}", ErrorUtil.getItemStackInfo(itemStack), e);
			}
			tooltip = Collections.singletonList(EnumChatFormatting.RED + Translator.translateToLocal("jei.tooltip.error.crash"));
		}
		FontRenderer fontRenderer = getFontRenderer(minecraft, itemStack);
		TooltipRenderer.drawHoveringText(minecraft, tooltip, mouseX, mouseY, fontRenderer);
	}

	@Nonnull
	private static List<String> getTooltip(@Nonnull Minecraft minecraft, @Nonnull ItemStack itemStack) {
		List<String> list = itemStack.getTooltip(minecraft.thePlayer, minecraft.gameSettings.advancedItemTooltips);
		for (int k = 0; k < list.size(); ++k) {
			if (k == 0) {
				list.set(k, itemStack.getRarity().rarityColor + list.get(k));
			} else {
				list.set(k, EnumChatFormatting.GRAY + list.get(k));
			}
		}

		int maxWidth = Constants.MAX_TOOLTIP_WIDTH;
		for (String tooltipLine : list) {
			int width = minecraft.fontRendererObj.getStringWidth(tooltipLine);
			if (width > maxWidth) {
				maxWidth = width;
			}
		}

		if (Config.isColorSearchEnabled()) {
			Collection<String> colorNames = Internal.getColorNamer().getColorNames(itemStack);
			if (!colorNames.isEmpty()) {
				String colorNamesString = Joiner.on(", ").join(colorNames);
				String colorNamesLocalizedString = EnumChatFormatting.GRAY + Translator.translateToLocalFormatted("jei.tooltip.item.colors", colorNamesString);
				list.addAll(minecraft.fontRendererObj.listFormattedStringToWidth(colorNamesLocalizedString, maxWidth));
			}
		}

		if (Config.isEditModeEnabled()) {
			list.add("");
			list.add(EnumChatFormatting.ITALIC + Translator.translateToLocal("gui.jei.editMode.description"));
			if (Config.isItemOnConfigBlacklist(itemStack, Config.ItemBlacklistType.ITEM)) {
				String description = EnumChatFormatting.YELLOW + Translator.translateToLocal("gui.jei.editMode.description.show");
				list.addAll(minecraft.fontRendererObj.listFormattedStringToWidth(description, maxWidth));
			} else {
				String description = EnumChatFormatting.YELLOW + Translator.translateToLocal("gui.jei.editMode.description.hide");
				list.addAll(minecraft.fontRendererObj.listFormattedStringToWidth(description, maxWidth));
			}

			if (Config.isItemOnConfigBlacklist(itemStack, Config.ItemBlacklistType.WILDCARD)) {
				String description = EnumChatFormatting.RED + Translator.translateToLocal("gui.jei.editMode.description.show.wild");
				list.addAll(minecraft.fontRendererObj.listFormattedStringToWidth(description, maxWidth));
			} else {
				String description = EnumChatFormatting.RED + Translator.translateToLocal("gui.jei.editMode.description.hide.wild");
				list.addAll(minecraft.fontRendererObj.listFormattedStringToWidth(description, maxWidth));
			}

			if (Config.isItemOnConfigBlacklist(itemStack, Config.ItemBlacklistType.MOD_ID)) {
				String description = EnumChatFormatting.BLUE + Translator.translateToLocal("gui.jei.editMode.description.show.mod.id");
				list.addAll(minecraft.fontRendererObj.listFormattedStringToWidth(description, maxWidth));
			} else {
				String description = EnumChatFormatting.BLUE + Translator.translateToLocal("gui.jei.editMode.description.hide.mod.id");
				list.addAll(minecraft.fontRendererObj.listFormattedStringToWidth(description, maxWidth));
			}
		}

		return list;
	}
}
