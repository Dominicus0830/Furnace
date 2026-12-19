// 월드(CraftWorld)의 살아 있는 Bukkit PersistentDataContainer — Paper 처럼 어느 스레드에서든 고치고, level.dat 의 BukkitValues 로 저장된다.
package org.domi.furnace.compat.paper;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;

public final class WorldPdc extends LivePdc {

    private final org.domi.furnace.api.world.World handle;

    public WorldPdc(org.domi.furnace.api.world.World handle) { this.handle = handle; }

    @Override
    protected boolean editNow(Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        handle.editWorldPersistentData(edit);
        return true;
    }

    @Override
    protected CompletableFuture<Boolean> editLater(Consumer<org.domi.furnace.api.persistence.PersistentDataContainer> edit) {
        handle.editWorldPersistentData(edit);
        return CompletableFuture.completedFuture(true);
    }

    @Override
    protected <T> T whenGone(Function<ItemPdc, T> op, boolean write) {
        throw new IllegalStateException("world PDC is always alive");
    }
}
