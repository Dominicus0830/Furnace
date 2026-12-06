package org.domi.furnace.compat.paper;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.MobState;

/** Paper CraftTameableAnimal·CraftAbstractHorse 의 주인·길들임 몸통(두 계층이 같이 쓴다). */
public final class TameableOps {

    private TameableOps() {}

    public static java.util.UUID owner(Entity h) { return EntityStates.read(h, MobState.class, MobState::ownerUuid, null, "Tameable#getOwnerUniqueId"); }

    public static void setOwnerUuid(Entity h, java.util.UUID owner) { EntityStates.write(h, MobState.class, s -> s.setOwnerUuid(owner), "Tameable#setOwner"); }

    public static void setTamed(Entity h, boolean tamed, boolean clearOwner) {
        EntityStates.write(h, MobState.class, s -> {
            s.setTamed(tamed);
            if (!tamed && clearOwner) s.setOwnerUuid(null);
        }, "Tameable#setTamed");
    }

    /** Paper getOwner: UUID 가 없으면 null, 접속한 플레이어(online 이 참일 때), 아니면 오프라인 플레이어. */
    public static org.bukkit.entity.AnimalTamer tamer(java.util.UUID id, boolean online) {
        if (id == null) return null;
        if (online) {
            org.bukkit.entity.Player p = org.bukkit.Bukkit.getPlayer(id);
            if (p != null) return p;
        }
        return org.bukkit.Bukkit.getOfflinePlayer(id);
    }
}
