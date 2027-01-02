package tehnut.resourceful.crops;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.oredict.OreDictionary;

public class ClientProxy extends ResourcefulCrops.Proxy {
    @Override
    void registerModels() {
        model(ResourcefulCrops.seed, 0, "seed");
        model(ResourcefulCrops.pouch, 0, "pouch");
        model(ResourcefulCrops.shard, 0, "shard");
        for (int i = 0; i < 5; i++) {
            model(ResourcefulCrops.essence, i, "essence_" + i);
            model(ResourcefulCrops.stone, i, "earth_stone");
        }
        model(Item.getItemFromBlock(ResourcefulCrops.ore), 0, "ore");
        model(Item.getItemFromBlock(ResourcefulCrops.ore), 1, "ore_nether");
    }

    private static void model(Item item, int meta, String name) {
        ModelLoader.setCustomModelResourceLocation(item, meta, new ModelResourceLocation(ResourcefulCrops.MODID + ":" + name, "inventory"));
    }

    /** Colours now, and again with every resource pack, whose pictures may have other colours. */
    @Override
    void seedsLoaded() {
        ((IReloadableResourceManager) Minecraft.getMinecraft().getResourceManager()).registerReloadListener(new IResourceManagerReloadListener() {
            @Override
            public void onResourceManagerReload(IResourceManager resources) {
                colorSeeds(resources);
            }
        });
    }

    private static void colorSeeds(IResourceManager resources) {
        long start = System.nanoTime();
        for (Seed seed : Seeds.all()) {
            if (seed.generateColor) {
                try {
                    seed.color = new Color(averageColor(resources, seed.inputs.get(0))).brighter().getRGB() & 0xFFFFFF;
                } catch (IOException | RuntimeException e) {
                    // An item that draws itself has no picture to read: the crop stays white.
                    ResourcefulCrops.LOG.debug("No colour for {}: {}", seed.key, e.toString());
                }
            }
        }
        ResourcefulCrops.LOG.info("Seed colours took {} ms", (System.nanoTime() - start) / 1000000);
    }

    private static int averageColor(IResourceManager resources, ItemStack stack) throws IOException {
        if (stack.getItemDamage() == OreDictionary.WILDCARD_VALUE) {
            stack = new ItemStack(stack.getItem());
        }
        TextureAtlasSprite sprite = Minecraft.getMinecraft().getRenderItem().getItemModelMesher().getItemModel(stack).getParticleTexture();
        ResourceLocation name = new ResourceLocation(sprite.getIconName());
        BufferedImage image = TextureUtil.readBufferedImage(resources.getResource(
                new ResourceLocation(name.getResourceDomain(), "textures/" + name.getResourcePath() + ".png")).getInputStream());
        int red = 0, green = 0, blue = 0, count = 0;
        // The first frame, when the picture is animated.
        for (int y = Math.min(image.getWidth(), image.getHeight()) - 1; y >= 0; y--) {
            for (int x = image.getWidth() - 1; x >= 0; x--) {
                int argb = image.getRGB(x, y);
                int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
                // Outlines and see-through pixels say nothing about the colour.
                if (argb >>> 24 > 127 && Math.max(r, Math.max(g, b)) > 31) {
                    red += r;
                    green += g;
                    blue += b;
                    count++;
                }
            }
        }
        return count == 0 ? Seed.WHITE : red / count << 16 | green / count << 8 | blue / count;
    }
}
