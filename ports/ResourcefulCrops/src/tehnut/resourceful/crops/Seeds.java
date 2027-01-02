package tehnut.resourceful.crops;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTException;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.oredict.OreDictionary;

/** Every seed, one JSON file each in config/resourcefulcrops/seeds. */
public final class Seeds {
    private static final Map<String, Seed> SEEDS = new LinkedHashMap<>();

    /** name, tier, material (an ore name or item[/damage]), how many a recipe of shards gives[, colour, seeds per craft]. */
    private static final String[] DEFAULTS = {
        "inky 0 dyeBlack 8", "rotting 0 minecraft:rotten_flesh 8", "feathery 0 minecraft:feather 8",
        "tin 1 ingotTin 4", "copper 1 ingotCopper 4", "aluminum 1 ingotAluminum 4", "zinc 1 ingotZinc 4",
        "coal 1 minecraft:coal 4", "charcoal 1 minecraft:coal/1 4", "saltpeter 1 dustSaltpeter 8", "salty 1 dustSalt 8",
        "leathery 1 minecraft:leather 4", "stringy 1 minecraft:string 8", "boney 1 minecraft:bone 4",
        "slimy 1 minecraft:slime_ball 4",
        "blazing 2 minecraft:blaze_rod 2", "ferrous 2 ingotIron 4", "golden 2 ingotGold 4", "lead 2 ingotLead 4",
        "silver 2 ingotSilver 4", "nickel 2 ingotNickel 4", "mithril 2 ingotMithril 4", "osmium 2 ingotOsmium 4",
        "ender 2 minecraft:ender_pearl 2", "teary 2 minecraft:ghast_tear 4", "creepy 2 minecraft:gunpowder 8",
        "skelesprout 2 minecraft:skull 1 #9FA49B 2", "brainy 2 minecraft:skull/2 1 #316932 2",
        "mindful 2 minecraft:skull/3 1 #E8BA83 2", "creepot 2 minecraft:skull/4 1 #47B24A 2",
        "glowing 2 dustGlowstone 8", "redstone 2 dustRedstone 8", "sulfur 2 dustSulfur 8", "lapis 2 gemLapis 8",
        "quartz 2 gemQuartz 4", "certus 2 crystalCertusQuartz 4", "ruby 2 gemRuby 8", "peridot 2 gemPeridot 8",
        "topaz 2 gemTopaz 8", "tanzanite 2 gemTanzanite 8", "malachite 2 gemMalachite 8", "sapphire 2 gemSapphire 8",
        "amber 2 gemAmber 8", "apatite 2 gemApatite 8",
        "witherwheat 3 minecraft:skull/1 1 #343433 2", "diamond 3 gemDiamond 1", "emerald 3 gemEmerald 1",
        "platinum 3 ingotPlatinum 1", "yellorium 3 ingotYellorium 2", "titanium 3 ingotTitanium 1", "desh 3 ingotDesh 1",
        "cobalt 3 ingotCobalt 1", "ardite 3 ingotArdite 1",
    };

    private Seeds() {
    }

    /** In tier order. */
    public static Collection<Seed> all() {
        return Collections.unmodifiableCollection(SEEDS.values());
    }

    /** Null for a seed whose file is gone, and for null. */
    public static Seed get(String key) {
        return SEEDS.get(key);
    }

    /** After every mod has its items and ore names. */
    static void load(File folder) {
        SEEDS.clear();
        if (folder.mkdirs()) {
            writeDefaults(folder);
        }
        File[] files = folder.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".json"));
        if (files == null) {
            ResourcefulCrops.LOG.error("{} is not a folder: there are no seeds", folder);
            return;
        }
        Arrays.sort(files);
        List<Seed> read = new ArrayList<>();
        int unused = 0;
        for (File file : files) {
            try {
                Seed seed = read(new JsonParser().parse(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8)).getAsJsonObject());
                if (seed == null) {
                    unused++;
                } else {
                    read.add(seed);
                }
            } catch (IOException | RuntimeException e) {
                // One broken file costs that seed only.
                ResourcefulCrops.LOG.error("{} was left out: {}", file, e.toString());
            }
        }
        read.sort(Comparator.comparingInt(seed -> seed.tier));
        for (Seed seed : read) {
            if (SEEDS.putIfAbsent(seed.key, seed) != null) {
                ResourcefulCrops.LOG.error("Two files are for the seed {}: the second was left out", seed.key);
            }
        }
        ResourcefulCrops.LOG.info("{} seeds loaded; {} are for materials no installed mod has", SEEDS.size(), unused);
    }

    /** Null when no installed mod has the seed's material or anything it gives. */
    static Seed read(JsonObject json) {
        String name = json.get("name").getAsString();
        String clean = name.replaceAll("[^a-zA-Z0-9]", "").toLowerCase(Locale.ROOT);
        int tier = json.get("tier").getAsInt();
        int craftAmount = json.get("craftAmount").getAsInt();
        if (clean.isEmpty() || tier < 0 || tier > 3 || craftAmount < 1 || craftAmount > 64) {
            throw new IllegalArgumentException("name needs letters, tier is 0 to 3, craftAmount 1 to 64");
        }
        List<ItemStack> inputs = new ArrayList<>();
        if (json.has("inputOre")) {
            inputs = OreDictionary.getOres(json.get("inputOre").getAsString());
        } else {
            for (JsonElement input : json.has("inputItem") ? Collections.singletonList(json.get("inputItem")) : json.getAsJsonArray("inputItems")) {
                ItemStack stack = stack(input.getAsJsonObject());
                if (stack != null) {
                    inputs.add(stack);
                }
            }
        }
        List<Seed.Output> outputs = new ArrayList<>();
        for (JsonElement output : json.getAsJsonArray("outputs")) {
            ItemStack stack = stack(output.getAsJsonObject().getAsJsonObject("item"));
            if (stack != null) {
                outputs.add(new Seed.Output(stack, shape(output.getAsJsonObject())));
            }
        }
        if (inputs.isEmpty() || outputs.isEmpty()) {
            return null;
        }
        JsonObject growth = json.has("growthRequirement") ? json.getAsJsonObject("growthRequirement") : new JsonObject();
        JsonObject overrides = json.has("overrides") ? json.getAsJsonObject("overrides") : new JsonObject();
        for (String unsupported : new String[] {"blockState", "seed", "shard", "pouch"}) {
            if (overrides.has(unsupported)) {
                ResourcefulCrops.LOG.warn("{}: \"{}\" under overrides is not supported on 1.8.9", name, unsupported);
            }
        }
        return new Seed(ResourcefulCrops.MODID + ":" + clean, name, tier, craftAmount,
                json.has("canFertilize") && json.get("canFertilize").getAsBoolean(),
                json.has("color") && !json.get("color").isJsonNull() ? Integer.decode(json.get("color").getAsString()) & 0xFFFFFF : null,
                inputs, outputs, number(growth, "minLight", 7), number(growth, "maxLight", 15),
                growth.has("requiredState") ? state(growth.getAsJsonObject("requiredState")) : null,
                overrides.has("langKey") ? overrides.get("langKey").getAsString() : null);
    }

    private static int number(JsonObject json, String name, int otherwise) {
        return json.has(name) ? json.get(name).getAsInt() : otherwise;
    }

    /** {"id": …, "amount": 1, "meta": 0, "nbt": "{…}"} or {"ore": …, "amount": 1}; null if no installed mod has it. */
    private static ItemStack stack(JsonObject json) {
        int amount = number(json, "amount", 1);
        if (json.has("ore")) {
            List<ItemStack> ores = OreDictionary.getOres(json.get("ore").getAsString());
            if (ores.isEmpty()) {
                return null;
            }
            ItemStack first = ores.get(0).copy();
            if (first.getItemDamage() == OreDictionary.WILDCARD_VALUE) {
                first.setItemDamage(0);
            }
            first.stackSize = amount;
            return first;
        }
        Item item = Item.itemRegistry.getObject(id(json.get("id")));
        if (item == null) {
            return null;
        }
        ItemStack stack = new ItemStack(item, amount, number(json, "meta", 0));
        if (json.has("nbt")) {
            try {
                stack.setTagCompound(JsonToNBT.getTagFromJson(json.get("nbt").getAsString()));
            } catch (NBTException e) {
                throw new IllegalArgumentException("nbt: " + e.getMessage());
            }
        }
        return stack;
    }

    /** "minecraft:coal", or {"domain": "minecraft", "path": "coal"} as the 1.12 version writes it. */
    private static ResourceLocation id(JsonElement json) {
        return json.isJsonObject() ? new ResourceLocation(json.getAsJsonObject().get("domain").getAsString(), json.getAsJsonObject().get("path").getAsString())
                : new ResourceLocation(json.getAsString());
    }

    /** {"id": …, "variant": "axis=y,…"} or {"id": …, "meta": 0}. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static IBlockState state(JsonObject json) {
        ResourceLocation id = id(json.get("id"));
        if (!Block.blockRegistry.containsKey(id)) {
            throw new IllegalArgumentException("requiredState: there is no block " + id);
        }
        Block block = Block.blockRegistry.getObject(id);
        if (json.has("meta")) {
            return block.getStateFromMeta(json.get("meta").getAsInt());
        }
        IBlockState state = block.getDefaultState();
        if (json.has("variant") && !json.get("variant").getAsString().equals("normal")) {
            for (String pair : json.get("variant").getAsString().split(",")) {
                String[] parts = pair.split("=", 2);
                Comparable found = null;
                for (IProperty property : state.getPropertyNames()) {
                    if (property.getName().equals(parts[0])) {
                        for (Object value : property.getAllowedValues()) {
                            if (property.getName((Comparable) value).equals(parts[parts.length - 1])) {
                                found = (Comparable) value;
                                state = state.withProperty(property, found);
                            }
                        }
                    }
                }
                if (found == null) {
                    throw new IllegalArgumentException("requiredState: " + id + " has no " + pair);
                }
            }
        }
        return state;
    }

    private static String[] shape(JsonObject output) {
        String shape = output.has("shape") ? output.get("shape").getAsString().toUpperCase(Locale.ROOT) : "DEFAULT";
        switch (shape) {
            case "DEFAULT":
                return null;
            case "2X2":
                return CropsConfig.Shape.TWO_BY_TWO.rows;
            case "3X3":
                return CropsConfig.Shape.THREE_BY_THREE.rows;
            case "CUSTOM":
                String format = output.get("customFormat").getAsString().replaceAll("^#|#$", "");
                String[] rows = format.split("#", -1);
                boolean fits = rows.length <= 3 && rows[0].length() <= 3 && format.indexOf('S') >= 0;
                for (String row : rows) {
                    fits &= row.length() == rows[0].length() && row.matches("[S ]+");
                }
                if (!fits) {
                    throw new IllegalArgumentException("customFormat is up to three rows of up to three S or spaces, as long as each other: " + format);
                }
                return rows;
            default:
                return CropsConfig.Shape.valueOf(shape).rows;
        }
    }

    static void writeDefaults(File folder) {
        Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
        for (String line : DEFAULTS) {
            String[] part = line.split(" ");
            boolean item = part[2].indexOf(':') >= 0;
            JsonObject json = new JsonObject();
            json.addProperty("name", part[0]);
            json.addProperty("tier", Integer.valueOf(part[1]));
            json.addProperty("craftAmount", part.length > 5 ? Integer.valueOf(part[5]) : Integer.valueOf(4));
            if (part.length > 4) {
                json.addProperty("color", part[4]);
            }
            json.add(item ? "inputItem" : "inputOre", item ? material(part[2], 1) : new JsonPrimitive(part[2]));
            JsonObject output = new JsonObject();
            output.add("item", material(part[2], Integer.parseInt(part[3])));
            output.addProperty("shape", "DEFAULT");
            JsonArray outputs = new JsonArray();
            outputs.add(output);
            json.add("outputs", outputs);
            File file = new File(folder, part[0] + ".json");
            try {
                Files.write(file.toPath(), gson.toJson(json).getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                ResourcefulCrops.LOG.error("{} could not be written: {}", file, e.toString());
            }
        }
    }

    private static JsonObject material(String material, int amount) {
        JsonObject json = new JsonObject();
        String[] parts = material.split("/");
        json.addProperty(material.indexOf(':') >= 0 ? "id" : "ore", parts[0]);
        json.addProperty("amount", amount);
        if (parts.length > 1) {
            json.addProperty("meta", Integer.valueOf(parts[1]));
        }
        return json;
    }
}
