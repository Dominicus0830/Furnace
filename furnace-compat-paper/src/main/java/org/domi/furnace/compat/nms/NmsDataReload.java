package org.domi.furnace.compat.nms;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Unit;
import net.minecraft.util.profiling.ProfilerFiller;
import org.domi.furnace.compat.CompatInternals;

/**
 * {@code ReloadableServerResources.listeners()}: 플러그인이 바닐라 다시 읽기를 직접 돌릴 때(CommandAPI 꼴) 서버가 그 자원 관리자의 팩을 그 차례대로 다시 읽는다.
 * 실패하면 바닐라처럼 future 가 실패로 끝나고 옛 데이터가 남는다. Paper 는 이 길에서 ServerResourcesReloadedEvent 를 부르지 않으므로 여기도 부르지 않는다.
 */
public final class NmsDataReload implements PreparableReloadListener {

    @Override
    public CompletableFuture<Void> reload(PreparationBarrier barrier, ResourceManager resources, ProfilerFiller prepareProfiler, ProfilerFiller applyProfiler,
                                          Executor background, Executor game) {
        List<String> packs = resources.listPacks().map(PackResources::packId).toList();
        // 바닐라: 준비가 다 끝나야 적용한다. 서버의 다시 읽기는 읽기와 적용이 한 덩어리라 차례가 온 뒤에 통째로 한다
        return barrier.wait(Unit.INSTANCE).thenCompose(u -> CompatInternals.get().reloadDataPacksQuietly(packs));
    }
}
