package tehnut.resourceful.crops;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Random;

import net.minecraft.block.BlockCrops;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemDye;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.World;

/** What the mod does in a world, for the game's test (CropsTest) and the one without a game (HeadlessTest). */
final class CropsChecks {
    static final BlockPos FIELD = new BlockPos(8, 60, 8);
    static int failed;

    private CropsChecks() {
    }

    static void all(World world, EntityPlayer player) {
        // The game works out no light next to chunks that are not there, and a player can appear far from here.
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                world.getChunkFromBlockCoords(FIELD.add(x * 16, 0, z * 16));
            }
        }
        recipes(world);
        field(world, player);
        growth(world);
        rules(world, player);
        ore(world);
    }

    static void writeSeeds(File seeds) throws Exception {
        Seeds.writeDefaults(seeds);
        write(seeds, "dark", "{\"name\":\"dark_one\",\"tier\":0,\"craftAmount\":1,\"canFertilize\":true,\"color\":\"#102030\","
                + "\"inputItem\":{\"id\":{\"domain\":\"minecraft\",\"path\":\"stick\"}},\"outputs\":[{\"item\":{\"id\":\"minecraft:stick\",\"amount\":3},"
                + "\"shape\":\"CUSTOM\",\"customFormat\":\"#S #SS#\"}],\"growthRequirement\":{\"minLight\":0,\"maxLight\":5,"
                + "\"requiredState\":{\"id\":\"minecraft:log\",\"variant\":\"axis=x,variant=birch\"}}}");
        write(seeds, "broken", "{\"name\":\"broken\", nonsense");
        write(seeds, "badtier", "{\"name\":\"badtier\",\"tier\":9,\"craftAmount\":1,\"inputOre\":\"gemDiamond\",\"outputs\":[]}");
    }

    private static void write(File folder, String name, String text) throws Exception {
        Files.write(new File(folder, name + ".json").toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    static void result(String name, boolean ok, Object detail) {
        failed += ok ? 0 : 1;
        System.out.println("[cropstest] RESULT " + name + (ok ? " PASS " : " FAIL ") + detail);
    }

    private static ItemStack craft(World world, ItemStack... grid) {
        InventoryCrafting table = new InventoryCrafting(new Container() {
            @Override
            public boolean canInteractWith(EntityPlayer player) {
                return true;
            }

            @Override
            public void onCraftMatrixChanged(net.minecraft.inventory.IInventory inventory) {
            }
        }, 3, 3);
        for (int i = 0; i < grid.length; i++) {
            table.setInventorySlotContents(i, grid[i]);
        }
        return CraftingManager.getInstance().findMatchingRecipe(table, world);
    }

    private static ItemStack[] ring(ItemStack around, ItemStack middle) {
        return new ItemStack[] {around, around, around, around, middle, around, around, around, around};
    }

    private static boolean is(ItemStack stack, net.minecraft.item.Item item, int amount, String key) {
        return stack != null && stack.getItem() == item && stack.stackSize == amount && (key == null || key.equals(ItemResourceful.key(stack)));
    }

    private static void recipes(World world) {
        Seed coal = Seeds.get("resourcefulcrops:coal"), dark = Seeds.get("resourcefulcrops:darkone");
        result("seeds", Seeds.all().size() == 26 + 1 && coal != null && dark != null && Seeds.get("resourcefulcrops:badtier") == null
                && Seeds.get("resourcefulcrops:tin") == null, Seeds.all().size());
        ItemStack c = new ItemStack(Items.coal), e = new ItemStack(ResourcefulCrops.essence, 1, 2), w = new ItemStack(Items.wheat_seeds);
        ItemStack shard = ResourcefulCrops.shard.stack(coal.key, 1), other = ResourcefulCrops.shard.stack("resourcefulcrops:slimy", 1);
        ItemStack seed = ResourcefulCrops.seed.stack(coal.key, 1), d = ResourcefulCrops.shard.stack(dark.key, 1);
        boolean[] ok = {
            is(craft(world, c, e, c, e, w, e, c, e, c), ResourcefulCrops.seed, 4, coal.key),
            is(craft(world, ring(shard, null)), Items.coal, 4, null),
            craft(world, other, shard, shard, shard, null, shard, shard, shard, shard) == null,
            is(craft(world, ring(other, null)), Items.slime_ball, 4, null),
            is(craft(world, ring(seed, seed)), ResourcefulCrops.pouch, 1, coal.key),
            is(craft(world, ResourcefulCrops.pouch.stack(coal.key, 1)), ResourcefulCrops.seed, 9, coal.key),
            is(craft(world, other, shard, shard, shard, new ItemStack(ResourcefulCrops.stone, 1, 1), shard, shard, shard, shard), ResourcefulCrops.stone, 1, null),
            craft(world, ring(d, new ItemStack(ResourcefulCrops.stone, 1, 1))) == null,
            is(craft(world, null, d, null, null, d, d), Items.stick, 3, null),
            // The same shape the other way round, as with every shaped recipe.
            is(craft(world, null, null, d, null, d, d), Items.stick, 3, null),
            is(craft(world, ring(new ItemStack(ResourcefulCrops.essence), new ItemStack(Items.diamond))), ResourcefulCrops.stone, 1, null),
        };
        result("recipes", !java.util.Arrays.toString(ok).contains("false"), java.util.Arrays.toString(ok));
    }

    static void soil(World world) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                world.setBlockState(FIELD.add(x, -2, z), Blocks.stone.getDefaultState());
                world.setBlockState(FIELD.add(x, -1, z), Blocks.farmland.getStateFromMeta(7));
            }
        }
    }

    private static List<EntityItem> items(World world) {
        return world.getEntitiesWithinAABB(EntityItem.class, new AxisAlignedBB(FIELD.add(-6, -6, -6), FIELD.add(6, 6, 6)));
    }

    private static String taken(World world) {
        StringBuilder text = new StringBuilder();
        for (EntityItem item : items(world)) {
            text.append(item.getEntityItem().stackSize).append(item.getEntityItem().getItem() == ResourcefulCrops.seed ? "seed " : "shard ")
                    .append(ItemResourceful.key(item.getEntityItem())).append(' ');
            item.setDead();
        }
        world.updateEntities();
        return text.toString();
    }

    private static void field(World world, EntityPlayer player) {
        soil(world);
        ItemStack pouch = ResourcefulCrops.pouch.stack("resourcefulcrops:coal", 5);
        boolean used = pouch.getItem().onItemUse(pouch, player, world, FIELD.down(), EnumFacing.UP, 0, 0, 0);
        int planted = 0;
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                Seed seed = BlockResourcefulCrop.seedAt(world, FIELD.add(x, 0, z));
                planted += seed != null && seed.name.equals("coal") ? 1 : 0;
            }
        }
        result("pouch", used && planted == 9 && pouch.stackSize == 4, planted + " planted, " + pouch.stackSize + " of 5 left");

        IBlockState young = world.getBlockState(FIELD), grown = young.withProperty(BlockCrops.AGE, 7);
        taken(world);
        world.setBlockState(FIELD, grown, 2);
        boolean kept = BlockResourcefulCrop.seedAt(world, FIELD) != null;
        boolean early = ResourcefulCrops.crop.onBlockActivated(world, FIELD.east(), world.getBlockState(FIELD.east()), player, EnumFacing.UP, 0, 0, 0);
        boolean harvested = ResourcefulCrops.crop.onBlockActivated(world, FIELD, grown, player, EnumFacing.UP, 0, 0, 0);
        String drops = taken(world);
        result("harvest", kept && !early && harvested && world.getBlockState(FIELD) == young && drops.equals("1shard resourcefulcrops:coal "), drops);

        world.setBlockState(FIELD, grown, 2);
        // As ItemInWorldManager.tryHarvestBlock does for a player who breaks it in survival.
        TileEntity tile = world.getTileEntity(FIELD);
        if (ResourcefulCrops.crop.removedByPlayer(world, FIELD, player, true)) {
            ResourcefulCrops.crop.harvestBlock(world, player, FIELD, grown, tile);
        }
        drops = taken(world);
        result("break", world.isAirBlock(FIELD) && drops.contains("1seed resourcefulcrops:coal") && drops.contains("1shard resourcefulcrops:coal"), drops);
    }

    /** The cheaper order of a random tick must not change how fast anything grows: compared with vanilla's on the same soil. */
    private static void growth(World world) {
        plant(world, "resourcefulcrops:coal");
        world.setBlockState(FIELD.up(2), Blocks.glowstone.getDefaultState());
        int grownOurs = 0, grownWheat = 0;
        long ours = 0, wheat = 0;
        Random random = new Random(1);
        for (int round = 0; round < 10; round++) {
            for (int kind = 0; kind < 2; kind++) {
                // Everything around stays the same, so that both have the same odds.
                IBlockState start = (kind == 0 ? ResourcefulCrops.crop : (BlockCrops) Blocks.wheat).getDefaultState();
                world.setBlockState(FIELD, start, 2);
                if (kind == 0) {
                    plant(world, "resourcefulcrops:coal");
                }
                int count = 0;
                long time = System.nanoTime();
                for (int i = 0; i < 20000; i++) {
                    start.getBlock().updateTick(world, FIELD, start, random);
                    if (world.getBlockState(FIELD) != start) {
                        count++;
                        world.setBlockState(FIELD, start, 2);
                    }
                }
                time = System.nanoTime() - time;
                if (kind == 0) {
                    grownOurs += count;
                    ours += round < 3 ? 0 : time;
                } else {
                    grownWheat += count;
                    wheat += round < 3 ? 0 : time;
                }
            }
        }
        // Not side by side with its own kind here, as the eight around were cleared.
        result("growth-rate", grownOurs > 1000 && Math.abs(grownOurs / (double) grownWheat - 1) < 0.05, grownOurs + " of 200000, wheat " + grownWheat);
        System.out.println("[cropstest] random tick: " + ours / 140000 + " ns, wheat's " + wheat / 140000 + " ns");
    }

    private static void plant(World world, String key) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x != 0 || z != 0) {
                    world.setBlockToAir(FIELD.add(x, 0, z));
                }
            }
        }
        world.setBlockState(FIELD, ResourcefulCrops.crop.getDefaultState(), 2);
        ((TileSeedContainer) world.getTileEntity(FIELD)).seedKey = key;
    }

    private static void rules(World world, EntityPlayer player) {
        // Lit by the glowstone above: too bright for the dark seed, whatever is under the soil.
        plant(world, "resourcefulcrops:darkone");
        IBlockState log = Seeds.get("resourcefulcrops:darkone").requiredState;
        world.setBlockState(FIELD.down(2), log);
        boolean bright = BlockResourcefulCrop.conditionsMet(world, FIELD);
        world.setBlockToAir(FIELD.up(2));
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                for (int y = 0; y <= 4; y++) {
                    if (y == 4 || Math.abs(x) == 3 || Math.abs(z) == 3) {
                        world.setBlockState(FIELD.add(x, y, z), Blocks.stone.getDefaultState());
                    }
                }
            }
        }
        boolean dark = BlockResourcefulCrop.conditionsMet(world, FIELD);
        boolean stays = ResourcefulCrops.crop.canBlockStay(world, FIELD, world.getBlockState(FIELD));
        world.setBlockState(FIELD.down(2), Blocks.log.getDefaultState());
        boolean wrongLog = BlockResourcefulCrop.conditionsMet(world, FIELD);
        plant(world, "resourcefulcrops:coal");
        boolean coalInTheDark = BlockResourcefulCrop.conditionsMet(world, FIELD);
        result("conditions", !bright && dark && stays && !wrongLog && !coalInTheDark,
                "bright " + bright + ", dark " + dark + ", stays " + stays + ", wrong log " + wrongLog + ", coal in the dark " + coalInTheDark);

        ItemStack meal = new ItemStack(Items.dye, 5, 15);
        boolean refused = !ItemDye.applyBonemeal(meal, world, FIELD, player) && meal.stackSize == 5;
        plant(world, "resourcefulcrops:darkone");
        boolean grew = ItemDye.applyBonemeal(meal, world, FIELD, player) && meal.stackSize == 4 && world.getBlockState(FIELD).getValue(BlockCrops.AGE) >= 2;
        result("bone-meal", refused && grew, refused + " " + grew);

        plant(world, "resourcefulcrops:gone");
        taken(world);
        for (int i = 0; i < 100; i++) {
            ResourcefulCrops.crop.updateTick(world, FIELD, world.getBlockState(FIELD), world.rand);
        }
        world.setBlockToAir(FIELD.down());
        String drops = taken(world);
        result("seed-without-file", world.isAirBlock(FIELD) && drops.equals("1seed resourcefulcrops:gone "), drops);
        for (BlockPos pos : BlockPos.getAllInBox(FIELD.add(-3, 0, -3), FIELD.add(3, 4, 3))) {
            world.setBlockToAir(pos);
        }
    }

    private static void ore(World world) {
        for (int x = 64; x < 64 + 48; x++) {
            for (int z = 64; z < 64 + 48; z++) {
                for (int y = 1; y < 18; y++) {
                    world.setBlockState(new BlockPos(x, y, z), Blocks.stone.getDefaultState(), 2);
                }
            }
        }
        ResourcefulCrops.ore.generate(new Random(5), 4, 4, world, null, null);
        int ores = 0;
        for (BlockPos pos : BlockPos.getAllInBox(new BlockPos(64, 1, 64), new BlockPos(111, 17, 111))) {
            ores += world.getBlockState(pos).getBlock() == ResourcefulCrops.ore ? 1 : 0;
        }
        result("ore", ores > 5 && ores < 60, ores + " in one chunk");
    }
}
