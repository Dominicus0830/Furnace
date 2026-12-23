package org.domi.furnace.compat.nms;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import org.domi.furnace.api.internal.ChunkInternals;

/**
 * 블록 엔티티 틱 목록({@code Level.blockEntityTickers}, 2026-12-23). 서버는 region 마다 목록을 따로 돌린다. 읽으면 그때의 모든 목록을 이은 사본이고, 넣으면 그 자리의
 * region 목록 끝에 들어가 서버가 틱마다 부른다. 플러그인이 넣은 것은 뺄 수 있지만 서버 블록 엔티티를 목록에서 빼는 것은 거절한다(블록 엔티티를 지우면 빠진다).
 */
public final class NmsBlockTickers extends AbstractList<TickingBlockEntity> {

    private final Level level;
    /** 서버 블록 엔티티의 보기({@link ServerTicker}) 또는 플러그인이 넣은 것({@link Added}). */
    private final List<Object> now;

    private NmsBlockTickers(Level level, List<Object> now) {
        this.level = level;
        this.now = now;
    }

    /** 필드 {@code Level.blockEntityTickers}. */
    public static List<TickingBlockEntity> of(Level self) {
        var world = self.getWorld().furnaceHandle();
        NmsLevels.bridge().claimWorld(world);
        List<Object> out = new ArrayList<>();
        try {
            for (var t : NmsChunks.bridge().blockEntityTickers(world).get(10, TimeUnit.SECONDS)) {
                out.add(t.plugin() instanceof Added a ? a : new ServerTicker(self, new BlockPos(t.x(), t.y(), t.z()), t.type()));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while reading the block entity tickers", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("could not read the block entity tickers of " + self.getWorld().getName(), e);
        }
        return new NmsBlockTickers(self, out);
    }

    /** 바닐라 {@code Level#addBlockEntityTicker}. */
    public static void add(Level level, TickingBlockEntity ticker) { put(level, ticker); }

    private static Added put(Level level, TickingBlockEntity ticker) {
        BlockPos p = ticker.getPos();
        var world = level.getWorld().furnaceHandle();
        Added added = new Added(ticker);
        boolean in = NmsOwner.call(world, p.getX(), p.getY(), p.getZ(), "Level#addBlockEntityTicker", () -> NmsChunks.bridge().addBlockEntityTickerNow(world, added));
        if (!in) throw new UnsupportedNmsCall("Level#addBlockEntityTicker", "the chunk at " + p.toShortString() + " is not loaded");
        return added;
    }

    @Override
    public TickingBlockEntity get(int index) { return now.get(index) instanceof Added a ? a.ticker : (TickingBlockEntity) now.get(index); }

    @Override
    public int size() { return now.size(); }

    @Override
    public boolean add(TickingBlockEntity ticker) {
        return now.add(put(level, ticker));
    }

    /** 플러그인이 넣은 것만 뺀다(다음 틱부터 안 돈다). */
    @Override
    public TickingBlockEntity remove(int index) {
        TickingBlockEntity old = get(index);
        if (!(now.get(index) instanceof Added a)) {
            throw new UnsupportedNmsCall("Level#blockEntityTickers.remove", "the server ticks its own block entities (" + old.getType() + " at " + old.getPos().toShortString() + ")");
        }
        a.dropped = true;
        now.remove(index);
        return old;
    }

    /** 플러그인이 넣은 틱 대상 하나. */
    private static final class Added implements ChunkInternals.PluginTicker {

        private final TickingBlockEntity ticker;
        private volatile boolean dropped;

        Added(TickingBlockEntity ticker) { this.ticker = ticker; }

        @Override
        public int x() { return ticker.getPos().getX(); }

        @Override
        public int y() { return ticker.getPos().getY(); }

        @Override
        public int z() { return ticker.getPos().getZ(); }

        @Override
        public boolean removed() { return dropped || ticker.isRemoved(); }

        @Override
        public void tick() { ticker.tick(); }

        @Override
        public String toString() { return ticker.getType() + " " + ticker.getPos().toShortString() + " (" + ticker.getClass().getName() + ")"; }
    }

    /** 서버 블록 엔티티 하나의 보기. */
    private record ServerTicker(Level level, BlockPos pos, String type) implements TickingBlockEntity {
        @Override
        public void tick() { throw new UnsupportedNmsCall("TickingBlockEntity#tick", "the server ticks its own block entities (" + type + " at " + pos.toShortString() + ")"); }

        @Override
        public boolean isRemoved() { return level.getBlockEntity(pos) == null; }

        @Override
        public BlockPos getPos() { return pos; }

        @Override
        public String getType() { return type; }
    }
}
