package net.minecraft.world;

import java.util.List;

import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumParticleTypes;

public abstract class World {
    public boolean field_72995_K;

    public <T> List<T> func_72872_a(Class<? extends T> type, AxisAlignedBB box) { return null; }

    public void func_175688_a(EnumParticleTypes type, double x, double y, double z, double dx, double dy, double dz, int... args) {}

    public void func_175689_h(BlockPos pos) {}
}
