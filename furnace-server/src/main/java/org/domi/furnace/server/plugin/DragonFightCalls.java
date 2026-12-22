// 바닐라 EndDragonFight 의 필드·메서드 하나를 서버 전투에서 읽고 쓰고 돌린다(ChunkInternals.dragonFight*Now — 호환 계층의 전투 보기가 부른다).
// 전투의 소유 region(엔드 (0,0) 청크 주인) 스레드에서만.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.internal.ChunkInternals;
import org.domi.furnace.api.internal.EntityOverrides;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.EndCrystal;
import org.domi.furnace.server.entity.EndDragonFight;
import org.domi.furnace.server.entity.EnderDragon;
import org.domi.furnace.server.entity.Entity;

final class DragonFightCalls {
    private DragonFightCalls() {}

    static Object read(EndDragonFight f, String field) {
        return switch (field) {
            case "dragonUUID" -> f.getDragonUUID();
            case "portalLocation" -> f.portalLocation() == null ? null : new BlockPos(f.portalLocation().x(), f.portalLocation().y(), f.portalLocation().z());
            case "respawnCrystals" -> f.respawnCrystals() == null ? null : f.respawnCrystals().stream().map(Entity::uuid).toList();
            default -> NamedFields.read(f, "EndDragonFight#" + field);
        };
    }

    @SuppressWarnings("unchecked")
    static void write(EndDragonFight f, String field, Object value) {
        switch (field) {
            case "dragonUUID" -> f.dragonUuid((UUID) value);
            case "portalLocation" -> f.portalLocation(value == null ? null : pos((BlockPos) value));
            case "respawnCrystals" -> f.respawnCrystals(value == null ? null : crystals(f, (List<UUID>) value));
            case "gateways" -> f.shareGateways((List<Integer>) value);
            default -> NamedFields.write(f, "EndDragonFight#" + field, value);
        }
    }

    static Object call(EndDragonFight f, ChunkInternals.DragonFightCall c) {
        switch (c.op()) {
            case "tick" -> f.tick();
            case "scanState" -> f.scanState();
            case "findOrCreateDragon" -> f.findOrCreateDragon();
            case "updatePlayers" -> f.updatePlayers();
            case "updateCrystalCount" -> f.updateCrystalCount();
            case "resetSpikeCrystals" -> f.resetSpikeCrystals();
            case "spawnNewGateway" -> {
                if (c.pos() == null) f.spawnNewGateway();
                else f.spawnNewGateway(pos(c.pos()));
            }
            case "spawnExitPortal" -> f.spawnExitPortal(c.flag());
            case "setRespawnStage" -> f.setRespawnStage(EndDragonFight.RespawnStage.valueOf(c.text()));
            case "createNewDragon" -> { return f.createNewDragon().uuid(); }
            case "updateDragon" -> f.updateDragon(entity(f, c.id(), EnderDragon.class));
            case "setDragonKilled" -> f.setDragonKilled(entity(f, c.id(), EnderDragon.class));
            case "tryRespawn" -> { return f.tryRespawn(); }
            case "respawnDragon" -> { return f.respawnDragon(crystals(f, c.ids())); }
            case "onCrystalDestroyed" -> {
                EntityOverrides.Hurt h = c.hurt();
                var src = ApiDamage.source(f.level(), h.type(), h.causing() == null ? null : h.causing().uniqueId(), h.direct() == null ? null : h.direct().uniqueId(), h.position());
                f.onCrystalDestroyed(entity(f, c.id(), EndCrystal.class), ApiDamage.of(path(h.type()), src.attacker()), src.attacker());
            }
            default -> throw new IllegalArgumentException("unknown dragon fight call: " + c.op());
        }
        return null;
    }

    private static List<EndCrystal> crystals(EndDragonFight f, List<UUID> ids) {
        List<EndCrystal> out = new ArrayList<>(ids.size());
        for (UUID id : ids) out.add(entity(f, id, EndCrystal.class));
        return out;
    }

    private static <T extends Entity> T entity(EndDragonFight f, UUID id, Class<T> type) {
        Entity e = f.level().entities().get(id);
        if (!type.isInstance(e)) throw new IllegalArgumentException("no " + type.getSimpleName() + " " + id + " in the region of the dragon fight");
        return type.cast(e);
    }

    private static String path(String type) { return type.startsWith("minecraft:") ? type.substring("minecraft:".length()) : type; }

    private static Pos pos(BlockPos p) { return new Pos(p.x(), p.y(), p.z()); }
}
