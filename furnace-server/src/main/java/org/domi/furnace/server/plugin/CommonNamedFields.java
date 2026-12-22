package org.domi.furnace.server.plugin;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.entity.AreaEffectCloud;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.EquipmentSlot;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.LivingEntity;

/**
 * 서버가 같은 이름·같은 꼴의 필드로 들지 않는 엔티티 값(12-22): {@link NamedEntityFields} 가 반사로 풀기 전에 이 표를 먼저 본다.
 * 꼴 — 경계 상자 {@code double[6]}, 처음 자리 {@code double[3]}(모르면 null), 물약 내용은 바닐라 저장 꼴 SNBT, 마지막으로 알린 장비는 칸마다 한 줄.
 * {@code LivingEntity#effectsDirty} 는 서버가 효과를 바꿀 때마다 곧바로 갱신해 늘 거짓이다 — 참을 쓰면 그 갱신(투명·발광·입자)을 지금 한 번 한다.
 */
final class CommonNamedFields {

    /** @param write null 이면 읽기 전용 */
    record Op<E extends Entity>(Class<E> owner, Function<E, Object> read, BiConsumer<E, Object> write) {
        Object get(Entity e, String key) { return read.apply(cast(e, key)); }

        void set(Entity e, String key, Object value) {
            E target = cast(e, key);
            if (write == null) throw new IllegalArgumentException(key + " is read-only");
            try {
                write.accept(target, value);
            } catch (ClassCastException | NullPointerException x) {
                throw new IllegalArgumentException(key + " does not take " + value, x);
            }
        }

        private E cast(Entity e, String key) {
            if (!owner.isInstance(e)) throw new IllegalArgumentException(e.type().name() + " has no field " + key);
            return owner.cast(e);
        }
    }

    private static final Map<String, Op<?>> OPS = new HashMap<>();

    static {
        put("Entity#bb", Entity.class, e -> {
            AABB b = e.boundingBox();
            return new double[] {b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()};
        }, (e, v) -> {
            double[] d = (double[]) v;
            if (d.length != 6) throw new IllegalArgumentException("Entity#bb takes 6 numbers");
            e.setBoundingBox(new AABB(d[0], d[1], d[2], d[3], d[4], d[5]));
        });
        put("Entity#spawnOrigin", Entity.class, Entity::spawnOrigin, (e, v) -> {
            double[] d = (double[]) v;
            if (d != null && d.length != 3) throw new IllegalArgumentException("Entity#spawnOrigin takes x, y, z");
            e.spawnOrigin(d);
        });
        put("LivingEntity#effectsDirty", LivingEntity.class, e -> false, (e, v) -> {
            if ((Boolean) v) e.updateEffectStatus();
        });
        for (EquipmentSlot s : EquipmentSlot.values()) {
            put("LivingEntity#lastEquipment/" + s.name(), LivingEntity.class, e -> ApiConvert.item(e.lastEquipment(s)),
                    (e, v) -> e.lastEquipment(s, ApiConvert.item((org.domi.furnace.api.item.ItemStack) v)));
        }
        put("AreaEffectCloud#potionContents", AreaEffectCloud.class, e -> ApiNbt.toApi(e.potionContentsTag()).toString(),
                (e, v) -> e.potionContentsTag(ApiNbt.toServer((org.domi.furnace.api.nbt.NbtCompound) org.domi.furnace.api.nbt.Snbt.parse((String) v))));
    }

    private CommonNamedFields() {}

    private static <E extends Entity> void put(String key, Class<E> owner, Function<E, Object> read, BiConsumer<E, Object> write) {
        OPS.put(key, new Op<>(owner, read, write));
    }

    /** 이 표가 맡는 이름이면 그 줄, 아니면 null. */
    static Op<?> of(String key) { return OPS.get(key); }
}
