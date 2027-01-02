package tehnut.resourceful.crops;

import net.minecraftforge.common.config.Config;

/** Filled in by modern189's Forge. Another Forge ignores the annotations, and the defaults below apply. */
@Config(modid = ResourcefulCrops.MODID, name = ResourcefulCrops.MODID + "/" + ResourcefulCrops.MODID)
public final class CropsConfig {
    @Config.Name("Harvest with right click")
    @Config.Comment("Right clicking a grown crop harvests and replants it.")
    public static boolean rightClickHarvest = true;

    @Config.Name("Generate Gaianite Ore")
    @Config.Comment("Generates ore in chunks that are new to the world.")
    public static boolean worldGeneration = true;

    @Config.Name("Seed recipes")
    @Config.Comment("Materials can be crafted into seeds. Turn off to use recipes of your own.")
    @Config.RequiresMcRestart
    public static boolean seedCrafting = true;

    @Config.Name("Pouch recipes")
    @Config.Comment("Nine seeds can be crafted into a pouch, which plants nine crops at once.")
    @Config.RequiresMcRestart
    public static boolean pouchCrafting = true;

    @Config.Name("Shard recipes")
    @Config.Comment("Shards can be crafted into what the crop is for. Turn off to use recipes of your own.")
    @Config.RequiresMcRestart
    public static boolean shardCrafting = true;

    @Config.Name("Shard recipe shape")
    @Config.Comment("For seeds whose file names no shape.")
    @Config.RequiresMcRestart
    public static Shape defaultShape = Shape.CHEST;

    public enum Shape {
        CHEST("SSS", "S S", "SSS"), CROSS(" S ", "SSS", " S "), TWO_BY_TWO("SS", "SS"), THREE_BY_THREE("SSS", "SSS", "SSS");

        final String[] rows;

        Shape(String... rows) {
            this.rows = rows;
        }
    }

    private CropsConfig() {
    }
}
