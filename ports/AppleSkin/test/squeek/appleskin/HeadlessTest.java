package squeek.appleskin;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import modern189.ports.Headless;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.FoodStats;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;

/** The numbers the mod shows against those the game comes to, with no window. */
public final class HeadlessTest {
    private static boolean failed;

    private HeadlessTest() {
    }

    public static void main(String[] args) throws Exception {
        Headless.start();
        eaten();
        hungry();
        blink();
        sync();
        System.exit(failed ? 1 : 0);
    }

    static FoodStats stats(int hunger, float saturation, float exhaustion) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("foodLevel", hunger);
        tag.setFloat("foodSaturationLevel", saturation);
        tag.setFloat("foodExhaustionLevel", exhaustion);
        FoodStats stats = new FoodStats();
        stats.readNBT(tag);
        return stats;
    }

    /** Every food of the game, at every level of hunger. */
    private static void eaten() {
        int checked = 0, wrong = 0;
        for (Item item : Item.itemRegistry) {
            if (!(item instanceof ItemFood)) {
                continue;
            }
            for (int meta = 0; meta < 4; meta++) {
                ItemStack stack = new ItemStack(item, 1, item.getHasSubtypes() ? meta : 0);
                for (int level = 0; level <= 20; level++) {
                    FoodStats stats = stats(level, level / 2f, 0);
                    Food food = Food.of(stack);
                    int hunger = food.hungerAfter(stats);
                    float saturation = food.saturationAfter(stats);
                    stats.addStats((ItemFood) item, stack);
                    checked++;
                    wrong += hunger != stats.getFoodLevel() || Math.abs(saturation - stats.getSaturationLevel()) > 0.001f ? 1 : 0;
                }
            }
        }
        result("eaten", checked > 1000 && wrong == 0 && Food.of(new ItemStack(Items.stick)) == null && Food.of(null) == null, checked + " meals, " + wrong + " wrong");
    }

    private static void hungry() {
        EntityPlayer player = Headless.player(Headless.world());
        ItemStack beef = new ItemStack(Items.cooked_beef), apple = new ItemStack(Items.golden_apple);
        boolean full = !Food.canEat(player, beef) && Food.canEat(player, apple);
        player.getFoodStats().setFoodLevel(19);
        result("hungry", full && Food.canEat(player, beef), "full " + full);
    }

    private static void blink() {
        float least = 1, most = 0, step = 0;
        for (int i = 0; i < 2800; i++) {
            float alpha = HungerBar.blink(i);
            least = Math.min(least, alpha);
            most = Math.max(most, alpha);
            step = Math.max(step, Math.abs(alpha - HungerBar.blink(i + 1)));
        }
        String shanks = "";
        for (float part : new float[] {1.5f, 1, 0.75f, 0.5f, 0.25f, 0}) {
            shanks += Food.quarter(part) + " ";
        }
        result("blink", HungerBar.blink(0) == 0 && least == 0 && most == 1 && step < 0.01f && shanks.equals("3 3 2 1 0 -1 "), "step " + step + ", " + shanks);
    }

    private static void sync() {
        FoodSync.Levels sent = new FoodSync.Levels(7.5f, 2.5f), got = new FoodSync.Levels();
        ByteBuf buf = Unpooled.buffer();
        sent.toBytes(buf);
        got.fromBytes(buf);
        result("sync", !got.differs(7.5f, 2.5f) && !got.differs(7.5f, 2.52f) && got.differs(7.5f, 2.6f) && got.differs(7, 2.5f)
                && buf.readableBytes() == 0, "");

        // In another dimension the same numbers are sent again, and to no one without the mod.
        EntityPlayer player = Headless.player(Headless.world());
        FoodSync server = new FoodSync();
        server.dimension(new PlayerEvent.PlayerChangedDimensionEvent(player, 0, -1));
        boolean none = server.told.isEmpty();
        server.told.put(player.getUniqueID(), sent);
        server.dimension(new PlayerEvent.PlayerChangedDimensionEvent(player, 0, -1));
        result("sync-again", none && server.told.get(player.getUniqueID()).differs(7.5f, 2.5f), "without the mod " + none);
    }

    private static void result(String name, boolean ok, String more) {
        failed |= !ok;
        System.out.println("RESULT " + name + (ok ? " PASS " : " FAIL ") + more);
    }
}
