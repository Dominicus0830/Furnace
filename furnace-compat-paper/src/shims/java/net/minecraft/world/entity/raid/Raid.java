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
 * 같은 습격은 늘 같은 객체다({@link Raids} 가 번호별로 든다). 습격 틱·파도 소환·습격자 넣고 빼기·저장은 서버가 돌리므로 이 보기에는 없다(부르면 H7 덫 —
 * 서버 틱이 정답, 두 번 돌리지 않는다). 플러그인이 습격을 새로 만드는 Paper 생성자도 같다(서버 습격 목록 밖 습격은 거짓 상태).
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
}
