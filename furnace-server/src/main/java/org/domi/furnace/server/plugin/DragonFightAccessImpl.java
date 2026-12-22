// 드래곤 전투 접근 객체의 서버 구현(World.editDragonFightNow·editDragonFight) — 엔드 (0,0) 주인 region 스레드에서 EndDragonFight 를 그대로 읽고 고친다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.bossbar.LiveBossBar;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.DragonFightAccess;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.EndCrystal;
import org.domi.furnace.server.entity.EndDragonFight;

final class DragonFightAccessImpl implements DragonFightAccess {

    private final EndDragonFight fight;

    DragonFightAccessImpl(EndDragonFight fight) { this.fight = fight; }

    EndDragonFight fight() { return fight; }

    @Override public UUID dragonUuid() { return fight.getDragonUUID(); }

    @Override
    public BlockPos portalLocation() {
        Pos p = fight.portalLocation();
        return p == null ? null : new BlockPos(p.x(), p.y(), p.z());
    }

    @Override
    public boolean generateEndPortal(boolean withPortals) {
        if (fight.portalLocation() != null || fight.findExitPortal() != null) return false;
        fight.spawnExitPortal(withPortals);
        return true;
    }

    @Override public boolean previouslyKilled() { return fight.hasPreviouslyKilledDragon(); }
    @Override public void setPreviouslyKilled(boolean killed) { fight.setPreviouslyKilled(killed); }
    @Override public boolean tryRespawn() { return fight.tryRespawn(); }

    @Override
    public boolean respawnWith(List<UUID> crystals) {
        List<EndCrystal> list = new ArrayList<>();
        for (UUID id : crystals) if (fight.entityByUuid(id) instanceof EndCrystal c) list.add(c);
        return fight.respawnDragon(list);
    }

    @Override
    public int respawnStage() {
        var s = fight.respawnStage();
        return s == null ? -1 : s.ordinal();
    }

    @Override
    public boolean setRespawnStage(int stage) {
        if (fight.respawnStage() == null) return false;
        fight.setRespawnStage(EndDragonFight.RespawnStage.values()[stage]);
        return true;
    }

    @Override public void resetCrystals() { fight.resetSpikeCrystals(); }
    @Override public int gatewaysLeft() { return fight.gateways().size(); }
    @Override public boolean spawnNewGateway() { return fight.spawnNewGatewayIfPossible(); }
    @Override public void spawnGatewayAt(BlockPos pos) { fight.spawnNewGateway(new Pos(pos.x(), pos.y(), pos.z())); }

    /** Paper getRespawnCrystals: 지워지지 않고 살아 있는 것만. */
    @Override
    public List<UUID> respawnCrystals() {
        List<UUID> out = new ArrayList<>();
        if (fight.respawnCrystals() == null) return out;
        for (EndCrystal c : fight.respawnCrystals()) if (!c.isRemoved() && c.isAlive()) out.add(c.uuid());
        return out;
    }

    @Override
    public List<UUID> healingCrystals() {
        List<UUID> out = new ArrayList<>();
        for (EndCrystal c : fight.getSpikeCrystals()) if (!c.isRemoved() && c.isAlive()) out.add(c.uuid());
        return out;
    }

    @Override public LiveBossBar bossBar() { return new ServerBossBarAccess(fight.dragonEvent(), fight.level()); }
}
