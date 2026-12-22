package net.minecraft.world.entity.raid;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.paper.RaidRef;

/**
 * 레벨의 습격 목록 shim(Mojang 이름, 설계 docs/compat/level-shim-roots-design-2026-12-16.md 1.2). 서버 습격을 비추는 보기 — {@code ServerLevel.raids} 는 레벨마다 이것 하나다.
 * 서버는 습격을 그 중심 칸을 가진 region 이 들므로 찾기는 칸이 있는 {@link #getNearbyRaid} 로 한다(그 칸의 소유 스레드에서). 습격 시작은 서버의 같은 메서드로 보낸다(12-22). 습격 목록 틱(나쁜 징조)·저장은
 * 서버가 돌리므로 이 보기에는 없다(부르면 H7 덫, 서버 틱이 정답). 같은 습격은 늘 같은 {@link Raid} 객체다.
 */
class Raids {

    private final ServerLevel level;
    private final java.util.concurrent.ConcurrentHashMap<Integer, Raid> furnaceViews = new java.util.concurrent.ConcurrentHashMap<>();

    /** 호환 모듈 전용 — 그 레벨의 서버 습격 보기. Paper 생성자 Raids(ServerLevel)(빈 습격 목록)와 겹치지 않게 Furnace 형식 인자를 하나 더 받는다. */
    public Raids(ServerLevel level, org.domi.furnace.api.world.World world) {
        this.level = java.util.Objects.requireNonNull(level, "level");
    }

    /** 호환 모듈 전용: 서버 습격 사본({@code Raider.raid} 가 건넨다)이 비추는 같은 습격 객체(없으면 만든다). */
    public Raid furnaceViewOf(org.domi.furnace.api.world.RaidInfo info) {
        return furnaceViews.computeIfAbsent(info.id(), id -> new Raid(new RaidRef(info), level));
    }

    /** 바닐라: 번호의 습격. 서버에서 습격은 중심 칸의 region 이 들어 번호만으로는 찾을 수 없다 — 이 보기가 이미 비춘 습격만 돌려준다. */
    public Raid get(int id) {
        Raid known = furnaceViews.get(id);
        if (known != null) return known;
        throw new UnsupportedNmsCall("Raids#get(" + id + ")", "Furnace finds a raid by its position (getNearbyRaid / ServerLevel#getRaidAt)");
    }

    /** 바닐라: 그 칸에서 거리 제곱 distSqr 안 활성 습격 중 중심이 가장 가까운 것(없으면 null). 그 칸의 소유 스레드에서. */
    public Raid getNearbyRaid(BlockPos pos, int distSqr) {
        var info = org.domi.furnace.compat.nms.NmsChunks.bridge().raidNearNow(level.getWorld().furnaceHandle(), pos.getX(), pos.getY(), pos.getZ(), distSqr);
        if (info == null) return null;
        return furnaceViews.computeIfAbsent(info.id(), id -> new Raid(new RaidRef(info), level));
    }

    private Raid start(net.minecraft.server.level.ServerPlayer player, BlockPos pos, String what) {
        try {
            var info = org.domi.furnace.compat.nms.NmsChunks.bridge().raidStartNow(level.getWorld().furnaceHandle(), player == null ? null : player.getUUID(),
                    new org.domi.furnace.api.world.BlockPos(pos.getX(), pos.getY(), pos.getZ()));
            return info == null ? null : furnaceViewOf(info);
        } catch (IllegalStateException refused) {
            throw new UnsupportedNmsCall("Raids#" + what, refused.getMessage());
        }
    }

    /** 바닐라 createOrExtendRaid: 서버의 같은 메서드(관전자·disableRaids·습격 없는 차원이면 null). 그 칸의 소유 스레드에서. */
    public Raid createOrExtendRaid(net.minecraft.server.level.ServerPlayer player, BlockPos pos) { return start(java.util.Objects.requireNonNull(player, "player"), pos, "createOrExtendRaid"); }

    /** 바닐라 getOrCreateRaid(비공개): 그 칸의 습격. 없을 때 목록에 넣지 않은 습격을 새로 만드는 갈래는 없다(UnsupportedNmsCall). */
    private Raid getOrCreateRaid(ServerLevel world, BlockPos pos) { return start(null, pos, "getOrCreateRaid"); }
}
