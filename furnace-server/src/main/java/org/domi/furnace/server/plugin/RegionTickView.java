// RegionTick 구현 — region 틱 하나 동안만 열린 보기. 그 region 을 돌리는 스레드에서, 열린 동안만 답한다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.world.RegionInfo;
import org.domi.furnace.api.world.RegionTick;
import org.domi.furnace.server.world.Region;

final class RegionTickView implements RegionTick {

    private final PluginHost host;
    private final Region region;
    private final boolean worldTicking;
    /** regionTickEnd 가 닫는다. 같은 region 스레드만 읽고 쓴다. */
    private boolean open = true;

    RegionTickView(PluginHost host, Region region, boolean worldTicking) {
        this.host = host;
        this.region = region;
        this.worldTicking = worldTicking;
    }

    void close() { open = false; }

    private void check() {
        if (!open) throw new IllegalStateException("RegionTick used after its region tick ended");
        if (!region.isOwnerThread()) throw new IllegalStateException("RegionTick used off its region thread: " + Thread.currentThread().getName());
    }

    @Override
    public String world() { return region.dimension(); }

    @Override
    public int regionId() { return region.id(); }

    @Override
    public long gameTime() {
        check();
        return region.gameTime();
    }

    @Override
    public boolean worldTicking() { return worldTicking; }

    @Override
    public boolean owns(int chunkX, int chunkZ) {
        check();
        return region.ownsChunk(chunkX, chunkZ);
    }

    @Override
    public int chunkCount() {
        check();
        return region.presentChunkCount();
    }

    @Override
    public List<Player> players() {
        check();
        List<Player> out = new ArrayList<>(region.players().size());
        for (var p : region.players().values()) out.add(host.player(p));
        return out;
    }

    @Override
    public RegionInfo info() {
        check();
        var w = host.world(region.dimension());
        return w == null ? null : w.region(region.id()).orElse(null);
    }
}
