// Paper CraftDragonBattle: 그 월드(엔드)의 드래곤 전투. 값을 돌려주는 것은 전투 주인 region(엔드 (0,0) 청크) 스레드에서만,
// 돌려줄 것이 없는 쓰기는 그 스레드가 아니면 예약한다(World.editDragonFight).
package org.bukkit.craftbukkit.boss;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.boss.BossBar;
import org.bukkit.boss.DragonBattle;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.EnderDragon;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.DragonFightAccess;
import org.domi.furnace.compat.paper.Compat;

public class CraftDragonBattle implements DragonBattle {

    private final String dimension;

    public CraftDragonBattle(String dimension) { this.dimension = dimension; }

    /** Paper 생성자: 레벨의 전투를 감싼다(플러그인이 new 로 만든 전투는 서버에 없어 UnsupportedNmsCall). */
    public CraftDragonBattle(net.minecraft.world.level.dimension.end.EndDragonFight handle) { this(org.domi.furnace.compat.nms.NmsDragonFight.dimension(handle)); }

    private org.domi.furnace.api.world.World world() { return Compat.furnace().world(dimension); }

    /** 전투를 소유 스레드에서 읽는다(전투가 사라졌으면 none). */
    private <T> T read(java.util.function.Function<DragonFightAccess, T> op, T none) {
        Object[] out = {none};
        world().editDragonFightNow(a -> out[0] = op.apply(a));
        @SuppressWarnings("unchecked") T t = (T) out[0];
        return t;
    }

    private void write(java.util.function.Consumer<DragonFightAccess> op, String what) {
        try {
            world().editDragonFightNow(op);
        } catch (org.domi.furnace.api.concurrent.ThreadOwnershipException notOwner) {
            org.domi.furnace.compat.paper.Owned.write(world().editDragonFight(op), what);
        }
    }

    @Override
    public EnderDragon getEnderDragon() {
        UUID id = read(DragonFightAccess::dragonUuid, null);
        return id != null && org.bukkit.Bukkit.getEntity(id) instanceof EnderDragon d ? d : null;
    }

    /** Paper: 부를 때마다 전투 dragonEvent 를 감싼 새 막대. */
    @Override
    public BossBar getBossBar() { return new org.domi.furnace.compat.paper.DragonFightBossBar(this); }

    /** 호환 모듈 전용 — 보스바가 쓰는 소유 스레드 읽기·쓰기. */
    public <T> T readFight(java.util.function.Function<DragonFightAccess, T> op, T none) { return read(op, none); }

    public void writeFight(java.util.function.Consumer<DragonFightAccess> op, String what) { write(op, what); }

    @Override
    public Location getEndPortalLocation() {
        BlockPos p = read(DragonFightAccess::portalLocation, null);
        return p == null ? null : new Location(Compat.world(dimension), p.x(), p.y(), p.z());
    }

    @Override
    public boolean generateEndPortal(boolean withPortals) { return read(a -> a.generateEndPortal(withPortals), false); }

    @Override
    public boolean hasBeenPreviouslyKilled() { return read(DragonFightAccess::previouslyKilled, false); }

    @Override
    public void setPreviouslyKilled(boolean previouslyKilled) { write(a -> a.setPreviouslyKilled(previouslyKilled), "DragonBattle#setPreviouslyKilled"); }

    @Override
    public void initiateRespawn() { write(DragonFightAccess::tryRespawn, "DragonBattle#initiateRespawn"); }

    /** Paper: 처치된 적 있고 부활 중이 아니면 — 포털이 없으면 만들고, 이 월드의 수정만으로 부활. */
    @Override
    public boolean initiateRespawn(java.util.Collection<EnderCrystal> enderCrystals) {
        List<UUID> ids = new ArrayList<>();
        if (enderCrystals != null) for (EnderCrystal c : enderCrystals) if (c != null && c.getWorld() == Compat.world(dimension)) ids.add(c.getUniqueId());
        return read(a -> {
            if (!a.previouslyKilled() || a.respawnStage() != -1) return false;
            a.generateEndPortal(true);
            return a.respawnWith(ids);
        }, false);
    }

    @Override
    public RespawnPhase getRespawnPhase() {
        int s = read(DragonFightAccess::respawnStage, -1);
        return s < 0 ? RespawnPhase.NONE : RespawnPhase.values()[s];
    }

    @Override
    public boolean setRespawnPhase(RespawnPhase phase) {
        if (phase == null || phase == RespawnPhase.NONE) throw new IllegalArgumentException("Invalid respawn phase provided: " + phase);
        int s = phase.ordinal();
        return read(a -> a.setRespawnStage(s), false);
    }

    @Override
    public void resetCrystals() { write(DragonFightAccess::resetCrystals, "DragonBattle#resetCrystals"); }

    @Override
    public int getGatewayCount() { return 20 - read(DragonFightAccess::gatewaysLeft, 20); }

    @Override
    public boolean spawnNewGateway() { return read(DragonFightAccess::spawnNewGateway, false); }

    @Override
    public void spawnNewGateway(io.papermc.paper.math.Position position) {
        BlockPos p = new BlockPos(position.blockX(), position.blockY(), position.blockZ());
        write(a -> a.spawnGatewayAt(p), "DragonBattle#spawnNewGateway");
    }

    @Override
    public List<EnderCrystal> getRespawnCrystals() { return crystals(read(DragonFightAccess::respawnCrystals, List.of())); }

    @Override
    public List<EnderCrystal> getHealingCrystals() { return crystals(read(DragonFightAccess::healingCrystals, List.of())); }

    private static List<EnderCrystal> crystals(List<UUID> ids) {
        List<EnderCrystal> out = new ArrayList<>();
        for (UUID id : ids) if (org.bukkit.Bukkit.getEntity(id) instanceof EnderCrystal c) out.add(c);
        return Collections.unmodifiableList(out);
    }

    @Override
    public int hashCode() { return dimension.hashCode(); }

    @Override
    public boolean equals(Object o) { return o instanceof CraftDragonBattle b && b.dimension.equals(dimension); }
}
