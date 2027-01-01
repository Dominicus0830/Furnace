package org.bukkit.craftbukkit;

import com.google.common.base.Preconditions;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.Raid;
import org.bukkit.entity.Raider;
import org.domi.furnace.api.world.RaidInfo;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.RaidBossBar;
import org.domi.furnace.compat.paper.RaidPdc;
import org.domi.furnace.compat.paper.RaidRef;

/**
 * Paper CraftRaid: 습격 한 건(Paper 는 NMS Raid 를 감싼다). Furnace 는 그 습격을 든 region 스레드에서만 읽고({@code RaidRef}),
 * 쓰기는 소유 스레드가 아니면 소유 스레드로 예약한다.
 */
public final class CraftRaid implements Raid {

    private static final int MAX_OMEN_LEVEL = 5;

    private final RaidRef ref;
    private org.bukkit.persistence.PersistentDataContainer pdc;

    public CraftRaid(RaidInfo info) { this.ref = new RaidRef(info); }

    /** Paper CraftRaid(Raid): NMS 습격 보기가 비추는 서버 습격(같은 습격이면 같은 값을 읽는다). */
    public CraftRaid(net.minecraft.world.entity.raid.Raid handle) { this.ref = handle.furnaceRef(); }

    /** Paper getHandle: 그 차원의 습격 목록에 든 NMS 습격. */
    public net.minecraft.world.entity.raid.Raid getHandle() {
        return ((CraftWorld) Compat.world(ref.dimension())).getHandle().furnaceRaids().furnaceViewOf(ref.info());
    }

    /** 호환 모듈 전용: 서버 습격 번호. */
    public int furnaceId() { return ref.info().id(); }

    /** 호환 모듈 전용: 마지막으로 본 모습(소유 스레드가 아니어도 된다). */
    public RaidInfo furnaceSeen() { return ref.seen(); }

    @Override
    public boolean isStarted() { return ref.info().started(); }

    @Override
    public long getActiveTicks() { return ref.info().activeTicks(); }

    @Override
    public int getBadOmenLevel() { return ref.info().omenLevel(); }

    @Override
    public void setBadOmenLevel(int badOmenLevel) {
        Preconditions.checkArgument(0 <= badOmenLevel && badOmenLevel <= MAX_OMEN_LEVEL, "Bad Omen level must be between 0 and %s", MAX_OMEN_LEVEL);
        ref.write(a -> a.setOmenLevel(badOmenLevel), "Raid#setBadOmenLevel");
    }

    @Override
    public Location getLocation() {
        RaidInfo i = ref.info();
        return new Location(Compat.world(i.dimension()), i.center().x(), i.center().y(), i.center().z());
    }

    @Override
    public RaidStatus getStatus() {
        return switch (ref.info().status()) {
            case STOPPED -> RaidStatus.STOPPED;
            case VICTORY -> RaidStatus.VICTORY;
            case LOSS -> RaidStatus.LOSS;
            case ONGOING -> RaidStatus.ONGOING;
        };
    }

    @Override
    public int getSpawnedGroups() { return ref.info().groupsSpawned(); }

    @Override
    public int getTotalGroups() { return ref.info().totalWaves(); }

    @Override
    public int getTotalWaves() { return ref.info().totalWaves() - (ref.info().omenLevel() > 1 ? 1 : 0); }

    @Override
    public float getTotalHealth() { return ref.info().raidersHealth(); }

    @Override
    public Set<UUID> getHeroes() { return Collections.unmodifiableSet(ref.info().heroes()); }

    @Override
    public List<Raider> getRaiders() {
        List<Raider> out = new ArrayList<>();
        for (UUID id : ref.info().raiders()) {
            if (org.bukkit.Bukkit.getEntity(id) instanceof Raider r) out.add(r);
        }
        return List.copyOf(out);
    }

    @Override
    public int getId() { return ref.id(); }

    @Override
    public org.bukkit.boss.BossBar getBossBar() { return new RaidBossBar(ref); }

    @Override
    public org.bukkit.persistence.PersistentDataContainer getPersistentDataContainer() {
        if (pdc == null) pdc = org.domi.furnace.compat.paper.PdcViews.craft(new RaidPdc(ref));
        return pdc;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        CraftRaid other = (CraftRaid) obj;
        return ref.same(other.ref);
    }

    @Override
    public int hashCode() { return 31 * ref.dimension().hashCode() + ref.id(); }
}
