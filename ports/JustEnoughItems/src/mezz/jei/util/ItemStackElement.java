package mezz.jei.util;

import com.google.common.base.Joiner;
import com.mojang.realmsclient.gui.ChatFormatting;
import mezz.jei.Internal;
import mezz.jei.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.GameData;
import net.minecraftforge.oredict.OreDictionary;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Collection;
import java.util.Locale;

/**
 * For getting properties of ItemStacks efficiently
 */
public class ItemStackElement {
	@Nonnull
	private final ItemStack itemStack;
	@Nonnull
	private final String displayName;
	@Nonnull
	private final String modNameString;
	// Read when a search first needs them: a big modpack has tens of thousands, and every start would wait.
	@Nullable
	private String searchString;
	@Nullable
	private String tooltipString;
	@Nullable
	private String oreDictString;
	@Nullable
	private String creativeTabsString;
	@Nullable
	private String colorString;

	@Nullable
	public static ItemStackElement create(@Nonnull ItemStack itemStack) {
		try {
			return new ItemStackElement(itemStack);
		} catch (RuntimeException | LinkageError e) {
			try {
				String itemStackInfo = ErrorUtil.getItemStackInfo(itemStack);
				Log.warning("Found a broken itemStack {}", itemStackInfo, e);
			} catch (RuntimeException e2) {
				Log.warning("Found a broken itemStack.", e2);
			}
			return null;
		}
	}

	private ItemStackElement(@Nonnull ItemStack itemStack) {
		this.itemStack = itemStack;
		Item item = itemStack.getItem();

		ResourceLocation itemResourceLocation = GameData.getItemRegistry().getNameForObject(item);
		String modId = itemResourceLocation.getResourceDomain().toLowerCase(Locale.ENGLISH);
		String modName = Internal.getItemRegistry().getModNameForItem(item).toLowerCase(Locale.ENGLISH);

		String displayName = itemStack.getDisplayName();
		if (displayName == null) {
			throw new NullPointerException("No display name for item. " + itemResourceLocation + ' ' + item.getClass());
		}
		this.displayName = displayName.toLowerCase();
		this.modNameString = modId + ' ' + modName;
	}

	@Nonnull
	private String createTooltipString() {
		try {
			EntityPlayer player = Minecraft.getMinecraft().thePlayer;
			String tooltipString = Joiner.on(' ').join(itemStack.getTooltip(player, false)).toLowerCase();
			tooltipString = ChatFormatting.stripFormatting(tooltipString);
			int modIdLength = modNameString.indexOf(' ');
			tooltipString = tooltipString.replace(modNameString.substring(0, modIdLength), "");
			tooltipString = tooltipString.replace(modNameString.substring(modIdLength + 1), "");
			return tooltipString.replace(displayName, "");
		} catch (RuntimeException | LinkageError ignored) {
			return "";
		}
	}

	@Nonnull
	private String createOreDictString() {
		StringBuilder oreDictStringBuilder = new StringBuilder();
		for (int oreId : OreDictionary.getOreIDs(itemStack)) {
			String oreName = OreDictionary.getOreName(oreId).toLowerCase(Locale.ENGLISH);
			oreDictStringBuilder.append(oreName).append(' ');
		}
		return oreDictStringBuilder.toString();
	}

	@Nonnull
	private String createCreativeTabsString() {
		StringBuilder creativeTabStringBuilder = new StringBuilder();
		try {
			for (CreativeTabs creativeTab : itemStack.getItem().getCreativeTabs()) {
				if (creativeTab != null) {
					String creativeTabName = I18n.format(creativeTab.getTranslatedTabLabel()).toLowerCase();
					creativeTabStringBuilder.append(creativeTabName).append(' ');
				}
			}
		} catch (RuntimeException | LinkageError e) {
			Log.warning("Couldn't read the creative tabs of {}", ErrorUtil.getItemStackInfo(itemStack), e);
		}
		return creativeTabStringBuilder.toString();
	}

	@Nonnull
	private String createColorString() {
		if (!Config.isColorSearchEnabled()) {
			return "";
		}
		try {
			Collection<String> colorNames = Internal.getColorNamer().getColorNames(itemStack);
			return Joiner.on(' ').join(colorNames).toLowerCase();
		} catch (RuntimeException | LinkageError e) {
			Log.warning("Couldn't read the colors of {}", ErrorUtil.getItemStackInfo(itemStack), e);
			return "";
		}
	}

	@Nonnull
	private String createSearchString() {
		StringBuilder searchStringBuilder = new StringBuilder(displayName);

		if (!Config.isPrefixRequiredForModNameSearch()) {
			searchStringBuilder.append(' ').append(getModNameString());
		}

		if (!Config.isPrefixRequiredForTooltipSearch()) {
			searchStringBuilder.append(' ').append(getTooltipString());
		}

		if (!Config.isPrefixRequiredForOreDictSearch()) {
			searchStringBuilder.append(' ').append(getOreDictString());
		}

		if (!Config.isPrefixRequiredForCreativeTabSearch()) {
			searchStringBuilder.append(' ').append(getCreativeTabsString());
		}

		if (!Config.isPrefixRequiredForColorSearch()) {
			searchStringBuilder.append(' ').append(getColorString());
		}

		return searchStringBuilder.toString();
	}

	@Nonnull
	public ItemStack getItemStack() {
		return itemStack;
	}

	@Nonnull
	public String getSearchString() {
		if (searchString == null) {
			searchString = createSearchString();
		}
		return searchString;
	}

	@Nonnull
	public String getModNameString() {
		return modNameString;
	}

	@Nonnull
	public String getTooltipString() {
		if (tooltipString == null) {
			tooltipString = createTooltipString();
		}
		return tooltipString;
	}

	@Nonnull
	public String getOreDictString() {
		if (oreDictString == null) {
			oreDictString = createOreDictString();
		}
		return oreDictString;
	}

	@Nonnull
	public String getCreativeTabsString() {
		if (creativeTabsString == null) {
			creativeTabsString = createCreativeTabsString();
		}
		return creativeTabsString;
	}

	@Nonnull
	public String getColorString() {
		if (colorString == null) {
			colorString = createColorString();
		}
		return colorString;
	}
}
