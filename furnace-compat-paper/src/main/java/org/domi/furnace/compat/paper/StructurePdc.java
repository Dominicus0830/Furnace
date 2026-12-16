// 구조물 시작점(CraftGeneratedStructure)의 살아 있는 Bukkit PersistentDataContainer — 호출마다 시작 청크 소유 스레드에서 BukkitValues 를 읽고 쓴다.
package org.domi.furnace.compat.paper;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;

public final class StructurePdc extends LivePdc {

    private final String dimension;
    private final int chunkX, chunkZ;
    private final String structure;
    /** 시작 청크가 내려간 뒤의 값(고쳐도 남지 않는다). */
    private ItemPdc detached;

    public StructurePdc(String dimension, int chunkX, int chunkZ, String structure) {
        this.dimension = dimension;
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.structure = structure;
    }

    @Override
    protected boolean editNow(Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        return Compat.furnace().world(dimension).editStructurePersistentDataNow(chunkX, chunkZ, structure, edit);
    }

    @Override
    protected CompletableFuture<Boolean> editLater(Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        return Compat.furnace().world(dimension).editStructurePersistentData(chunkX, chunkZ, structure, edit);
    }

    @Override
    protected <T> T whenGone(Function<ItemPdc, T> op, boolean write) {
        if (detached == null) {
            detached = new ItemPdc(null);
            detached.useContext(getAdapterContext());
        }
        return op.apply(detached);
    }
}
