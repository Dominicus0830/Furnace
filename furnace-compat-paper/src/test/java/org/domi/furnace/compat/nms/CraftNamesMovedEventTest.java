package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** org.spigotmc 의 옛 타기·내리기 이벤트는 org.bukkit 이름으로 바꿔 올린다(Paper Commodore). */
class CraftNamesMovedEventTest {

    @Test
    void movedEventNamesAreRewritten() {
        assertEquals("org/bukkit/event/entity/EntityDismountEvent", CraftNames.canonicalInternal("org/spigotmc/event/entity/EntityDismountEvent"));
        assertEquals("org/bukkit/event/entity/EntityMountEvent", CraftNames.canonicalInternal("org/spigotmc/event/entity/EntityMountEvent"));
        assertEquals("org.bukkit.event.entity.EntityMountEvent", CraftNames.canonical("org.spigotmc.event.entity.EntityMountEvent"));
        assertEquals("org/spigotmc/event/player/PlayerSpawnLocationEvent", CraftNames.canonicalInternal("org/spigotmc/event/player/PlayerSpawnLocationEvent"));
    }
}
