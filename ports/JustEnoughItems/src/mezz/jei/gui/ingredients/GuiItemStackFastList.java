package mezz.jei.gui.ingredients;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemModelMesher;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.item.ItemStack;

import mezz.jei.config.Config;
import mezz.jei.gui.Focus;
import mezz.jei.util.ErrorUtil;
import mezz.jei.util.ItemStackElement;
import mezz.jei.util.Log;

public class GuiItemStackFastList {
	private final List<GuiItemStackFast> renderItemsAll = new ArrayList<>();
	private final List<GuiItemStackFast> renderItemsBuiltIn = new ArrayList<>();
	private final List<GuiItemStackFast> renderItems2d = new ArrayList<>();
	private final List<GuiItemStackFast> renderItems3d = new ArrayList<>();
	/** Those of the current frame that cannot be in a batch. */
	private final List<GuiItemStackFast> alone = new ArrayList<>();

	public void clear() {
		renderItemsAll.clear();
		renderItemsBuiltIn.clear();
		renderItems2d.clear();
		renderItems3d.clear();
	}

	public int size() {
		return renderItemsAll.size();
	}

	public void add(GuiItemStackFast guiItemStack) {
		renderItemsAll.add(guiItemStack);
	}

	public void set(int i, List<ItemStackElement> itemList) {
		renderItemsBuiltIn.clear();
		renderItems2d.clear();
		renderItems3d.clear();

		ItemModelMesher itemModelMesher = Minecraft.getMinecraft().getRenderItem().getItemModelMesher();

		for (GuiItemStackFast guiItemStack : renderItemsAll) {
			if (i >= itemList.size()) {
				guiItemStack.clear();
			} else {
				ItemStack stack = itemList.get(i).getItemStack();
				IBakedModel bakedModel = itemModelMesher.getItemModel(stack);
				guiItemStack.setItemStack(stack);
				if (bakedModel.isBuiltInRenderer()) {
					renderItemsBuiltIn.add(guiItemStack);
				} else if (bakedModel.isGui3d()) {
					renderItems3d.add(guiItemStack);
				} else {
					renderItems2d.add(guiItemStack);
				}
			}
			i++;
		}
	}

	@Nullable
	public Focus getFocusUnderMouse(int mouseX, int mouseY) {
		GuiItemStackFast hovered = getHovered(mouseX, mouseY);
		if (hovered != null) {
			return new Focus(hovered.getItemStack());
		}
		return null;
	}

	@Nullable
	private GuiItemStackFast getHovered(int mouseX, int mouseY) {
		for (GuiItemStackFast guiItemStack : renderItemsAll) {
			if (guiItemStack.isMouseOver(mouseX, mouseY)) {
				return guiItemStack;
			}
		}
		return null;
	}

	private void renderModels(List<GuiItemStackFast> items, boolean gui3d, @Nullable GuiItemStackFast hovered) {
		float scale = gui3d ? 20.0F : 32.0F;
		GlStateManager.pushMatrix();
		GlStateManager.scale(scale, scale, -scale);

		alone.clear();
		if (Config.isEditModeEnabled()) {
			alone.addAll(items);
			alone.remove(hovered);
		} else {
			Tessellator tessellator = Tessellator.getInstance();
			tessellator.getWorldRenderer().begin(7, DefaultVertexFormats.ITEM);
			for (GuiItemStackFast guiItemStack : items) {
				if (hovered != guiItemStack) {
					try {
						if (!guiItemStack.addToBatch(tessellator.getWorldRenderer(), gui3d)) {
							alone.add(guiItemStack);
						}
					} catch (RuntimeException | LinkageError e) {
						Log.error("Caught a crash while drawing {}, hiding it", ErrorUtil.getItemStackInfo(guiItemStack.getItemStack()), e);
						guiItemStack.clear();
					}
				}
			}
			GlStateManager.pushMatrix();
			GuiItemStackFast.setUpBatch(gui3d);
			tessellator.draw();
			GlStateManager.popMatrix();
		}

		for (GuiItemStackFast guiItemStack : alone) {
			guiItemStack.renderItemAndEffectIntoGUI();
		}
		GlStateManager.popMatrix();
	}

	/** renders all ItemStacks and returns hovered gui item stack for later render pass */
	@Nullable
	public GuiItemStackFast render(@Nonnull Minecraft minecraft, boolean isMouseOver, int mouseX, int mouseY) {
		GuiItemStackFast hovered = null;
		if (isMouseOver) {
			hovered = getHovered(mouseX, mouseY);
		}

		RenderHelper.enableGUIStandardItemLighting();

		RenderItem renderItem = minecraft.getRenderItem();
		TextureManager textureManager = minecraft.getTextureManager();
		renderItem.zLevel += 50.0F;

		textureManager.bindTexture(TextureMap.locationBlocksTexture);
		textureManager.getTexture(TextureMap.locationBlocksTexture).setBlurMipmap(false, false);
		GlStateManager.enableRescaleNormal();
		GlStateManager.enableAlpha();
		GlStateManager.alphaFunc(516, 0.1F);
		GlStateManager.enableBlend();
		GlStateManager.blendFunc(770, 771);
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

		// 3d Items
		GlStateManager.enableLighting();
		renderModels(renderItems3d, true, hovered);

		// 2d Items
		GlStateManager.disableLighting();
		renderModels(renderItems2d, false, hovered);

		GlStateManager.disableAlpha();
		GlStateManager.disableBlend();
		GlStateManager.disableRescaleNormal();
		GlStateManager.disableLighting();

		textureManager.bindTexture(TextureMap.locationBlocksTexture);
		textureManager.getTexture(TextureMap.locationBlocksTexture).restoreLastBlurMipmap();

		renderItem.zLevel -= 50.0F;

		// built-in render Items
		for (GuiItemStackFast guiItemStack : renderItemsBuiltIn) {
			if (hovered != guiItemStack) {
				guiItemStack.renderSlow();
			}
		}

		for (GuiItemStackFast guiItemStack : renderItemsAll) {
			if (hovered != guiItemStack) {
				guiItemStack.renderOverlay(minecraft);
			}
		}

		RenderHelper.disableStandardItemLighting();

		return hovered;
	}
}
