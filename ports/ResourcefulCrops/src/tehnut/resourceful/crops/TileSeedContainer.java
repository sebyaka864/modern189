package tehnut.resourceful.crops;

import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;

/** Which seed a crop was grown from. It never ticks. */
public class TileSeedContainer extends TileEntity {
    /** Null only in a crop nobody planted (placed by a command). */
    String seedKey;

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        seedKey = tag.hasKey("seedKey") ? tag.getString("seedKey") : null;
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        if (seedKey != null) {
            tag.setString("seedKey", seedKey);
        }
    }

    /** A crop that grows is still the same crop. */
    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    @Override
    public Packet getDescriptionPacket() {
        NBTTagCompound tag = new NBTTagCompound();
        writeToNBT(tag);
        return new S35PacketUpdateTileEntity(pos, 0, tag);
    }

    @Override
    public void onDataPacket(NetworkManager net, S35PacketUpdateTileEntity packet) {
        String before = seedKey;
        readFromNBT(packet.getNbtCompound());
        // Sent again each time the crop grows: the chunk is drawn again only when the colour may have changed.
        if (seedKey != null && !seedKey.equals(before)) {
            worldObj.markBlockRangeForRenderUpdate(pos, pos);
        }
    }
}
