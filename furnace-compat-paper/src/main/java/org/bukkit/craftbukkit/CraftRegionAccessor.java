package org.bukkit.craftbukkit;

import org.bukkit.RegionAccessor;

/**
 * Paper CraftRegionAccessor — 월드({@link CraftWorld})와 생성 중 영역({@link org.bukkit.craftbukkit.generator.CraftLimitedRegion})의 공통 상위
 * (T-264 P2c). Paper 는 여기서 NMS 레벨 위에 RegionAccessor 를 한 번에 구현하지만, Furnace 는 두 하위 클래스가 각자 자기 손잡이(서버 월드·생성 영역)로
 * 구현한다 — 상위 사슬만 Paper 와 같다. Paper 의 추상 멤버(getHandle 등)는 T-261 껍데기 멤버가 합친다.
 */
public abstract class CraftRegionAccessor implements RegionAccessor {

    /** Bukkit 형 → 종류(Paper CraftEntityTypes 의 등록 표와 같다: 종류마다 getEntityClass). */
    private static final java.util.Map<Class<?>, org.bukkit.entity.EntityType> SPAWN_TYPES = spawnTypes();

    private static java.util.Map<Class<?>, org.bukkit.entity.EntityType> spawnTypes() {
        java.util.Map<Class<?>, org.bukkit.entity.EntityType> out = new java.util.HashMap<>();
        for (var t : org.bukkit.entity.EntityType.values()) {
            if (t.getEntityClass() != null && t != org.bukkit.entity.EntityType.PLAYER && t != org.bukkit.entity.EntityType.FISHING_BOBBER) out.put(t.getEntityClass(), t);
        }
        return out;
    }

    /** 만들 종류와, 만든 뒤 넣기 전에 한 번 부르는 손질(없으면 null). */
    record SpawnTarget(org.bukkit.entity.EntityType type, java.util.function.Consumer<org.bukkit.entity.Entity> prepare) {}

    /** Paper createEntity 의 형 고르기: 묶음 형은 대표 종류로 바꾸고, 만들 수 없는 형은 같은 문구로 거절한다. */
    final SpawnTarget spawnTarget(Class<? extends org.bukkit.entity.Entity> clazz) {
        Class<?> target = clazz;
        java.util.function.Consumer<org.bukkit.entity.Entity> prepare = null;
        if (clazz == org.bukkit.entity.AbstractArrow.class) target = org.bukkit.entity.Arrow.class;
        else if (clazz == org.bukkit.entity.AbstractHorse.class) target = org.bukkit.entity.Horse.class;
        else if (clazz == org.bukkit.entity.Fireball.class || clazz == org.bukkit.entity.SizedFireball.class) target = org.bukkit.entity.LargeFireball.class;
        else if (clazz == org.bukkit.entity.LingeringPotion.class) {
            target = org.bukkit.entity.ThrownPotion.class;
            prepare = e -> ((org.bukkit.entity.ThrownPotion) e).setItem(new org.bukkit.inventory.ItemStack(org.bukkit.Material.LINGERING_POTION, 1));
        } else if (clazz == org.bukkit.entity.Minecart.class) target = org.bukkit.entity.minecart.RideableMinecart.class;
        else if (clazz == org.bukkit.entity.SplashPotion.class) target = org.bukkit.entity.ThrownPotion.class;
        else if (clazz == org.bukkit.entity.TippedArrow.class) {
            target = org.bukkit.entity.Arrow.class;
            prepare = e -> ((org.bukkit.entity.Arrow) e).setBasePotionType(org.bukkit.potion.PotionType.WATER);
        }
        org.bukkit.entity.EntityType type = SPAWN_TYPES.get(target);
        if (type == null) {
            if (org.bukkit.craftbukkit.entity.CraftEntity.class.isAssignableFrom(target)) {
                throw new IllegalArgumentException(String.format("Cannot spawn an entity from its CraftBukkit implementation class '%s' use the Bukkit class instead. You can get the Bukkit representation via Entity#getType()#getEntityClass()", target.getName()));
            }
            throw new IllegalArgumentException("Cannot spawn an entity for " + target.getName());
        }
        if (this instanceof org.bukkit.World w && !type.isEnabledByFeature(w)) throw new IllegalArgumentException("Cannot spawn an entity for " + target.getName() + " because it is not an enabled feature");
        return new SpawnTarget(type, prepare);
    }

    /** Paper {@code makeEntity(location, clazz)}: 만들기만 하고 월드에 넣지 않는다(NMS 몸통이 부른다 — 달걀이 부화시킬 때). 생성 중 영역에는 아직 길이 없다. */
    public net.minecraft.world.entity.Entity makeEntity(org.bukkit.Location location, Class<? extends org.bukkit.entity.Entity> clazz) throws IllegalArgumentException {
        throw new org.domi.furnace.compat.paper.UnsupportedFeature("CraftRegionAccessor#makeEntity", "entities in a region being generated are not available yet (T-218)");
    }
}
