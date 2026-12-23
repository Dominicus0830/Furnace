package org.domi.furnace.compat.nms;

import org.domi.furnace.api.internal.LevelInternals;

/** 레벨에 붙은 작은 자리들의 서버 다리({@link LevelInternals}, 2026-12-23). */
public final class NmsLevels {
    private NmsLevels() {}

    public static LevelInternals bridge() { return org.domi.furnace.api.Furnace.server().internals().levels(); }

    /** 그 월드 폴더의 level.dat 에 적힌 월드 생성 설정(없거나 못 읽으면 null). 월드를 만든 뒤 바뀌지 않는 값이다. */
    public static net.minecraft.nbt.CompoundTag savedWorldGen(org.domi.furnace.api.world.World world) {
        java.nio.file.Path file = world.levelFolder().resolve("level.dat");
        if (!java.nio.file.Files.isRegularFile(file)) return null;
        try {
            var data = net.minecraft.nbt.NbtIo.readCompressed(file, net.minecraft.nbt.NbtAccounter.unlimitedHeap()).getCompound("Data");
            return data.contains("WorldGenSettings") ? data.getCompound("WorldGenSettings") : null;
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
