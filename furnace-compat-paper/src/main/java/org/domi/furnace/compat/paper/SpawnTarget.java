package org.domi.furnace.compat.paper;

/**
 * Bukkit 형으로 엔티티를 만들 때 고른 종류와, 만든 뒤 넣기 전에 한 번 부르는 손질(없으면 null).
 * Paper 의 CraftRegionAccessor 에 없는 모양이라 그 클래스 밖에 둔다(CraftHierarchyTest).
 */
public record SpawnTarget(org.bukkit.entity.EntityType type, java.util.function.Consumer<org.bukkit.entity.Entity> prepare) {

    /** Bukkit 형 → 종류(Paper CraftEntityTypes 의 등록 표와 같다: 종류마다 getEntityClass). */
    private static final java.util.Map<Class<?>, org.bukkit.entity.EntityType> SPAWN_TYPES = spawnTypes();

    private static java.util.Map<Class<?>, org.bukkit.entity.EntityType> spawnTypes() {
        java.util.Map<Class<?>, org.bukkit.entity.EntityType> out = new java.util.HashMap<>();
        for (var t : org.bukkit.entity.EntityType.values()) {
            if (t.getEntityClass() != null && t != org.bukkit.entity.EntityType.PLAYER && t != org.bukkit.entity.EntityType.FISHING_BOBBER) out.put(t.getEntityClass(), t);
        }
        return out;
    }

    /** Paper createEntity 의 형 고르기: 묶음 형은 대표 종류로 바꾸고, 만들 수 없는 형은 같은 문구로 거절한다. */
    public static SpawnTarget of(org.bukkit.RegionAccessor where, Class<? extends org.bukkit.entity.Entity> clazz) {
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
            prepare = e -> ((org.bukkit.entity.Arrow) e).setBasePotionData(new org.bukkit.potion.PotionData(org.bukkit.potion.PotionType.WATER));
        }
        org.bukkit.entity.EntityType type = SPAWN_TYPES.get(target);
        if (type == null) {
            if (org.bukkit.craftbukkit.entity.CraftEntity.class.isAssignableFrom(target)) {
                throw new IllegalArgumentException(String.format("Cannot spawn an entity from its CraftBukkit implementation class '%s' use the Bukkit class instead. You can get the Bukkit representation via Entity#getType()#getEntityClass()", target.getName()));
            }
            throw new IllegalArgumentException("Cannot spawn an entity for " + target.getName());
        }
        if (where instanceof org.bukkit.World w && !type.isEnabledByFeature(w)) throw new IllegalArgumentException("Cannot spawn an entity for " + target.getName() + " because it is not an enabled feature");
        return new SpawnTarget(type, prepare);
    }
}
