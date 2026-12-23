package net.minecraft.world.entity.raid;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.domi.furnace.api.world.RaidInfo;
import org.domi.furnace.api.world.RaidStatus;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.paper.RaidRef;

/**
 * 습격 shim(Mojang 이름, 설계 docs/compat/level-shim-roots-design-2026-12-16.md 1.2). 서버 습격 한 건을 비추는 보기 — 값은 {@link RaidRef} 로 그 습격을 든
 * region 스레드에서 곧바로 읽고 쓴다(다른 스레드면 ThreadOwnershipException, Paper 도 주 스레드 밖 접근은 잘못이다). 습격이 내려가 사라졌으면 마지막 모습을 읽는다.
 * 같은 습격은 늘 같은 객체다({@link Raids} 가 번호별로 든다). 습격 틱·파도 소환·습격자 넣고 빼기·저장은 서버 습격의 같은 메서드로 보낸다(RaidCall, 12-22).
 * Paper 생성자로 만든 습격은 서버 습격 객체를 하나 만들되 월드 습격 목록에는 넣지 않는다(바닐라와 같다 — 목록 틱도 저장도 받지 않고, {@link #tick} 을 부르면 돈다, 12-23).
 * 몸통이 이 클래스 메서드만 부르는 Paper 메서드(isOver·getEnchantOdds 등)는 생성기가 Paper 몸통으로 합친다.
 */
class Raid {

    private final RaidRef furnaceRef;
    private final ServerLevel level;
    /** 바닐라 파도 수(난이도로 정해진 뒤 바뀌지 않는다 — 나쁜 징조 덤 파도는 빼고). */
    public final int numGroups;

    /**
     * 호환 모듈 전용 — {@link Raids} 가 서버 습격마다 하나 만든다. 생성기 표지(ShimCtor) 생성자가 아닌 까닭: 표지 생성자면 감싸개로 보여 이 클래스의 Paper 이름 필드
     * ({@code level}·{@code numGroups})를 읽는 Paper 몸통이 합쳐지지 않는다(서명 기준선에 이유를 적었다).
     */
    public Raid(RaidRef ref, ServerLevel level) {
        this.furnaceRef = java.util.Objects.requireNonNull(ref, "ref");
        this.level = java.util.Objects.requireNonNull(level, "level");
        RaidInfo info = ref.info();
        this.numGroups = info.totalWaves() - (info.omenLevel() > 1 ? 1 : 0);
    }

    /** 바닐라 생성자: 목록 밖 새 습격. 중심 칸의 소유 스레드에서. */
    public Raid(int id, ServerLevel level, BlockPos center) {
        this(level, id, new org.domi.furnace.api.world.BlockPos(center.getX(), center.getY(), center.getZ()), null, new java.util.concurrent.atomic.AtomicReference<>());
    }

    /** 바닐라 생성자: 저장된 태그의 습격(목록 밖). 태그가 적은 중심 칸의 소유 스레드에서. */
    public Raid(ServerLevel level, net.minecraft.nbt.CompoundTag nbt) {
        this(level, 0, null, nbt.furnace(), new java.util.concurrent.atomic.AtomicReference<>());
    }

    private Raid(ServerLevel level, int id, org.domi.furnace.api.world.BlockPos center, org.domi.furnace.api.nbt.NbtCompound tag, java.util.concurrent.atomic.AtomicReference<Object> view) {
        this(outside(level, id, center, tag, view), level);
        view.set(this);
    }

    private static RaidRef outside(ServerLevel level, int id, org.domi.furnace.api.world.BlockPos center, org.domi.furnace.api.nbt.NbtCompound tag, java.util.concurrent.atomic.AtomicReference<Object> view) {
        try {
            return RaidRef.outside(level.getWorld().furnaceHandle(), id, center, tag, view);
        } catch (IllegalStateException refused) {
            throw new UnsupportedNmsCall("Raid#<init>", refused.getMessage());
        }
    }

    /** 호환 모듈 전용 — 비추는 서버 습격. */
    public RaidRef furnaceRef() { return furnaceRef; }

    private RaidInfo info() { return furnaceRef.info(); }

    private <T> T access(java.util.function.Function<org.domi.furnace.api.world.RaidAccess, T> op, String what) {
        java.util.concurrent.atomic.AtomicReference<T> out = new java.util.concurrent.atomic.AtomicReference<>();
        if (!furnaceRef.editNow(a -> out.set(op.apply(a)))) {
            throw new UnsupportedNmsCall("Raid#" + what, "the raid is no longer loaded on the server");
        }
        return out.get();
    }

    private volatile net.minecraft.server.level.ServerBossEvent furnaceBossEvent;

    /** 호환 모듈 전용(필드 {@code raidEvent}): 서버 습격 막대의 보기(늘 같은 객체). */
    public net.minecraft.server.level.ServerBossEvent furnaceBossEvent() {
        var e = furnaceBossEvent;
        if (e == null) {
            synchronized (this) {
                e = furnaceBossEvent;
                if (e == null) furnaceBossEvent = e = org.domi.furnace.compat.nms.NmsLiveBossEvent.raid(furnaceRef);
            }
        }
        return e;
    }

    public int getId() { return furnaceRef.id(); }

    public net.minecraft.world.level.Level getLevel() { return level; }

    public BlockPos getCenter() {
        var c = info().center();
        return new BlockPos(c.x(), c.y(), c.z());
    }

    public boolean isStarted() { return info().started(); }

    public boolean isActive() { return info().active(); }

    public int getGroupsSpawned() { return info().groupsSpawned(); }

    public boolean hasFirstWaveSpawned() { return info().groupsSpawned() > 0; }

    public boolean isBetweenWaves() { return info().betweenWaves(); }

    public boolean isStopped() { return info().status() == RaidStatus.STOPPED; }

    public boolean isVictory() { return info().status() == RaidStatus.VICTORY; }

    public boolean isLoss() { return info().status() == RaidStatus.LOSS; }

    public boolean isInProgress() { return info().status() == RaidStatus.ONGOING; }

    public int getRaidOmenLevel() { return info().omenLevel(); }

    public int getMaxRaidOmenLevel() { return 5; }

    /** 바닐라는 값을 그대로 넣는다. 서버 습격은 0..5 만 들므로 그 밖은 거절한다(거짓 단계를 만들지 않는다). */
    public void setRaidOmenLevel(int level) {
        if (level < 0 || level > getMaxRaidOmenLevel()) {
            throw new UnsupportedNmsCall("Raid#setRaidOmenLevel(" + level + ")", "Furnace raids keep the omen level within 0.." + getMaxRaidOmenLevel());
        }
        access(a -> {
            a.setOmenLevel(level);
            return null;
        }, "setRaidOmenLevel");
    }

    public int getTotalRaidersAlive() { return info().raidersAlive(); }

    public float getHealthOfLivingRaiders() { return info().raidersHealth(); }

    public float getTotalHealth() { return access(org.domi.furnace.api.world.RaidAccess::totalHealth, "getTotalHealth"); }

    public void stop() {
        access(a -> {
            a.stop();
            return null;
        }, "stop");
    }

    public void addHeroOfTheVillage(net.minecraft.world.entity.Entity entity) {
        UUID id = entity.getUUID();
        access(a -> {
            a.addHero(id);
            return null;
        }, "addHeroOfTheVillage");
    }

    public Raider getLeader(int wave) {
        UUID id = access(a -> a.leader(wave), "getLeader");
        return id == null ? null : raider(id);
    }

    /** 바닐라: 파도별 습격자 전부(HashSet). */
    public Set<Raider> getAllRaiders() { return new HashSet<>(raiders()); }

    /** Paper: 파도별 습격자를 한 목록으로. */
    public Collection<Raider> getRaiders() { return raiders(); }

    private List<Raider> raiders() {
        List<Raider> out = new ArrayList<>();
        for (UUID id : info().raiders()) {
            Raider r = raider(id);
            if (r != null) out.add(r);
        }
        return out;
    }

    private Raider raider(UUID id) {
        var handle = level.getWorld().furnaceHandle().entityByUuidNow(id);
        if (handle.isEmpty()) return null;
        var bukkit = org.domi.furnace.compat.paper.Compat.entity(handle.get());
        return bukkit instanceof org.bukkit.craftbukkit.entity.CraftEntity c && c.getHandle() instanceof Raider r ? r : null;
    }

    // ------------------------------------------------------------------ 서버 습격의 같은 이름 메서드(12-22, RaidCall)

    private Object call(org.domi.furnace.api.internal.ChunkInternals.RaidCall c) {
        return access(a -> {
            try {
                return org.domi.furnace.compat.nms.NmsChunks.bridge().raidCallNow(a, c);
            } catch (IllegalArgumentException refused) {
                throw new UnsupportedNmsCall("Raid#" + c.op(), refused.getMessage());
            }
        }, c.op());
    }

    private Object call(String op) { return call(new org.domi.furnace.api.internal.ChunkInternals.RaidCall(op)); }

    private Object call(String op, int wave, int n, Raider raider, BlockPos pos, boolean flag) {
        return call(new org.domi.furnace.api.internal.ChunkInternals.RaidCall(op, wave, n, raider == null ? null : raider.getUUID(),
                pos == null ? null : new org.domi.furnace.api.world.BlockPos(pos.getX(), pos.getY(), pos.getZ()), flag));
    }

    private static BlockPos pos(Object v) {
        return v instanceof org.domi.furnace.api.world.BlockPos p ? new BlockPos(p.x(), p.y(), p.z()) : null;
    }

    /** 바닐라 tick: 서버 습격의 틱 한 번(서버가 매 틱 도는 것에 더해 — Paper 에서 직접 부른 것과 같다). */
    public void tick() { call("tick"); }

    /** 호환 모듈 전용: 바닐라 absorbRaidOmen — 플레이어의 습격 징조를 이 습격의 단계에 더한다. */
    boolean furnaceAbsorbOmen(net.minecraft.server.level.ServerPlayer player) {
        return (Boolean) call(new org.domi.furnace.api.internal.ChunkInternals.RaidCall("absorbRaidOmen", 0, 0, player.getUUID(), null, false));
    }

    public void updateBossbar() { call("updateBossbar"); }

    private void updatePlayers() { call("updatePlayers"); }

    private void updateRaiders() { call("updateRaiders"); }

    private void moveRaidCenterToNearbyVillageSection() { call("moveRaidCenterToNearbyVillageSection"); }

    private boolean shouldSpawnGroup() { return (Boolean) call("shouldSpawnGroup"); }

    private void spawnGroup(BlockPos pos) { call("spawnGroup", 0, 0, null, pos, false); }

    private void playSound(BlockPos pos) { call("playSound", 0, 0, null, pos, false); }

    private void setCenter(BlockPos pos) { call("setCenter", 0, 0, null, pos, false); }

    private java.util.Optional<BlockPos> getValidSpawnPos(int proximity) { return java.util.Optional.ofNullable(pos(call("getValidSpawnPos", proximity, 0, null, null, false))); }

    private BlockPos findRandomSpawnPos(int proximity, int tries) { return pos(call("findRandomSpawnPos", proximity, tries, null, null, false)); }

    public void setLeader(int wave, Raider raider) { call("setLeader", wave, 0, raider, null, false); }

    public void removeLeader(int wave) { call("removeLeader", wave, 0, null, null, false); }

    /** 바닐라 addWaveMob. 월드에 있는 습격자만(월드 밖이면 UnsupportedNmsCall — 서버 습격은 월드의 몹을 든다). */
    public boolean addWaveMob(int wave, Raider raider, boolean updateHealth) { return (Boolean) call("addWaveMob", wave, 0, raider, null, updateHealth); }

    /** 바닐라 joinRaid. {@link #addWaveMob} 과 같은 제한. */
    public void joinRaid(int wave, Raider raider, BlockPos pos, boolean existing) { call("joinRaid", wave, 0, raider, pos, existing); }

    public void removeFromRaid(Raider raider, boolean wanderedOut) { call("removeFromRaid", 0, 0, raider, null, wanderedOut); }

    /** 바닐라 save: 서버가 raids.dat 에 적는 것과 같은 태그를 더한다. */
    public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag nbt) {
        var t = net.minecraft.nbt.CompoundTag.fromFurnace((org.domi.furnace.api.nbt.NbtCompound) call("save"));
        for (String k : t.getAllKeys()) nbt.put(k, t.get(k));
        return nbt;
    }
}
