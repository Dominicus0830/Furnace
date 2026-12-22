// 습격 접근 객체의 서버 구현(World.editRaidNow·editRaid) — 소유 region 스레드에서 서버 Raid 를 그대로 읽고 고친다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.domi.furnace.api.bossbar.BossBar;
import org.domi.furnace.api.persistence.PersistentDataContainer;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.RaidAccess;
import org.domi.furnace.api.world.RaidInfo;
import org.domi.furnace.server.world.raid.Raid;

final class RaidAccessImpl implements RaidAccess {
    private final Raid raid;
    private final Function<Raid, RaidInfo> toApi;

    RaidAccessImpl(Raid raid, Function<Raid, RaidInfo> toApi) {
        this.raid = raid;
        this.toApi = toApi;
    }

    Raid raid() { return raid; }

    @Override
    public RaidInfo info() { return toApi.apply(raid); }

    @Override
    public void stop() { raid.stop(); }

    @Override
    public float totalHealth() { return raid.totalHealth(); }

    @Override
    public UUID leader(int wave) {
        var r = raid.getLeader(wave);
        return r == null ? null : r.uuid();
    }

    @Override
    public void addHero(UUID entity) { raid.heroesOfTheVillage().add(java.util.Objects.requireNonNull(entity, "entity")); }

    @Override
    public void setOmenLevel(int level) {
        int max = raid.maxRaidOmenLevel();
        if (level < 0 || level > max) throw new IllegalArgumentException("Bad Omen level must be between 0 and " + max);
        raid.setRaidOmenLevel(level);
    }

    @Override
    public PersistentDataContainer persistentData() { return new NbtPersistentData(raid.bukkitValues(), false); }

    @Override
    public Bar bar() {
        Set<BossBar.Flag> flags = EnumSet.noneOf(BossBar.Flag.class);
        for (BossBar.Flag f : BossBar.Flag.values()) if ((raid.barFlags() & 1 << f.ordinal()) != 0) flags.add(f);
        List<UUID> players = new ArrayList<>();
        for (var p : raid.barPlayers()) players.add(p.uuid());
        return new Bar(raid.barName(), raid.barProgress(), BossBar.Color.values()[raid.barColor()], BossBar.Overlay.values()[raid.barOverlay()],
                flags, raid.barVisible(), players);
    }

    @Override
    public void barName(Text name) { raid.setBarNameApi(java.util.Objects.requireNonNull(name, "name")); }

    @Override
    public void barProgress(float progress) { raid.setBarProgressApi(progress); }

    @Override
    public void barStyle(BossBar.Color color, BossBar.Overlay overlay) { raid.setBarStyleApi(color.ordinal(), overlay.ordinal()); }

    @Override
    public void barFlags(Set<BossBar.Flag> flags) {
        int bits = 0;
        for (BossBar.Flag f : flags) bits |= 1 << f.ordinal();
        raid.setBarFlagsApi(bits);
    }

    @Override
    public void barVisible(boolean visible) { raid.setBarVisibleApi(visible); }

    @Override
    public void addBarPlayer(UUID player) {
        raid.addBarPlayerApi(player);
    }

    @Override
    public void removeBarPlayer(UUID player) {
        for (var p : new ArrayList<>(raid.barPlayers())) if (p.uuid().equals(player)) raid.removeBarPlayerApi(p);
    }

    @Override
    public void clearBarPlayers() { raid.removeAllBarPlayersApi(); }
}
