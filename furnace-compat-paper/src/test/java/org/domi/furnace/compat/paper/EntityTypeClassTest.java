package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.junit.jupiter.api.Test;

/** EntityType 의 엔티티 클래스·옛 번호(Paper 1.21.1 표). */
class EntityTypeClassTest {

    @Test
    void entityClassAndLegacyId() {
        assertSame(org.bukkit.entity.Zombie.class, EntityType.ZOMBIE.getEntityClass());
        assertEquals(54, EntityType.ZOMBIE.getTypeId());
        assertSame(EntityType.ZOMBIE, EntityType.fromId(54));
        assertSame(org.bukkit.entity.minecart.RideableMinecart.class, EntityType.MINECART.getEntityClass());
        assertNull(EntityType.UNKNOWN.getEntityClass());
        assertEquals(-1, EntityType.PLAYER.getTypeId());
        assertNull(EntityType.fromId(-1));
        assertNull(EntityType.fromId(Integer.MAX_VALUE));
    }

    @Test
    void everyKnownTypeHasAClassAndAliveMatchesIt() {
        for (EntityType t : EntityType.values()) {
            if (t == EntityType.UNKNOWN) continue;
            Class<? extends Entity> c = t.getEntityClass();
            assertNotNull(c, t.name());
            assertEquals(LivingEntity.class.isAssignableFrom(c), t.isAlive(), t.name());
        }
        assertTrue(EntityType.ZOMBIE.isAlive());
        assertTrue(!EntityType.ARROW.isAlive());
    }
}
