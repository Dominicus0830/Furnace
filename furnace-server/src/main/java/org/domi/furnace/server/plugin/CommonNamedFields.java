package org.domi.furnace.server.plugin;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.entity.AbstractArrow;
import org.domi.furnace.server.entity.AreaEffectCloud;
import org.domi.furnace.server.entity.Creeper;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.EquipmentSlot;
import org.domi.furnace.server.entity.Interaction;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.LightningBolt;
import org.domi.furnace.server.entity.LivingEntity;
import org.domi.furnace.server.entity.Mooshroom;
import org.domi.furnace.server.entity.Panda;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.Rider;
import org.domi.furnace.server.entity.ZombieVillager;

/**
 * 서버가 같은 이름·같은 꼴의 필드로 들지 않는 엔티티 값(12-22): {@link NamedEntityFields} 가 반사로 풀기 전에 이 표를 먼저 본다.
 * 꼴 — 경계 상자 {@code double[6]}, 처음 자리 {@code double[3]}(모르면 null), 물약 내용은 바닐라 저장 꼴 SNBT, 마지막으로 알린 장비는 칸마다 한 줄.
 * 번호·UUID 여럿은 쉼표로 이은 글, 거래는 {@code List<MerchantRecipe>}, 소문은 저장 꼴 SNBT 이고 없으면 모두 null.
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

    private static org.domi.furnace.server.world.gameevent.VibrationSystem.Data vibration(Entity e) {
        if (e instanceof org.domi.furnace.server.world.gameevent.VibrationSystem s) return s.getVibrationData();
        throw new IllegalArgumentException(e.type().name() + " hears no vibrations");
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
        put("LivingEntity#health", LivingEntity.class, LivingEntity::health, (e, v) -> e.setHealth((Float) v));   // 바닐라 setHealth: 값만(0 이어도 죽음 처리는 없다)
        for (EquipmentSlot s : EquipmentSlot.values()) {
            put("LivingEntity#lastEquipment/" + s.name(), LivingEntity.class, e -> ApiConvert.item(e.lastEquipment(s)),
                    (e, v) -> e.lastEquipment(s, ApiConvert.item((org.domi.furnace.api.item.ItemStack) v)));
        }
    }

    static {
        put("Leashable#leashHolder", Entity.class, e -> leashable(e).getLeashHolder() == null ? null : BrainValues.uuidOf(leashable(e).getLeashHolder()),
                (e, v) -> leashable(e).leashData(v == null ? null : rider(e, v.toString()), leashable(e).leashPending()));
        put("Leashable#leashPending", Entity.class, e -> leashable(e).leashPending() instanceof org.domi.furnace.server.block.Pos p ? BrainValues.toApi(p) : leashable(e).leashPending(),
                (e, v) -> leashable(e).leashData(leashable(e).getLeashHolder(), v instanceof org.domi.furnace.api.world.BlockPos p ? new org.domi.furnace.server.block.Pos(p.x(), p.y(), p.z()) : (java.util.UUID) v));
        put("LivingEntity#attributesToSync", LivingEntity.class, e -> names(e.attributes().pendingSync()), (e, v) -> e.attributes().pendingSync(attributes(v)));
        put("LivingEntity#dirtyAttribute", LivingEntity.class, e -> null, (e, v) -> attributes(v).forEach(e.attributes()::markDirty));
        put("LivingEntity#forcedEffect", LivingEntity.class, e -> null, (e, v) -> {   // [종류, 지속, 세기, 주변, 입자, 그림]
            var f = (java.util.List<?>) v;
            e.forceAddEffect(EntityStateImpl.Living.toServer(new org.domi.furnace.api.entity.MobEffect((String) f.get(0), (Integer) f.get(1), (Integer) f.get(2),
                    (Boolean) f.get(3), (Boolean) f.get(4), (Boolean) f.get(5))));
        });
        // 알레이·워든의 진동 자료: 진동은 저장 꼴(없으면 null), 선택기는 후보와 틱을 함께 담은 저장 꼴
        put("Data#currentVibration", Entity.class, e -> vibration(e).getCurrentVibration() == null ? null : ApiNbt.toApi(vibration(e).getCurrentVibration().save()), (e, v) -> {
            var info = v == null ? null : org.domi.furnace.server.world.gameevent.VibrationSystem.VibrationInfo.load(ApiNbt.toServer((org.domi.furnace.api.nbt.NbtCompound) v));
            if (v != null && info == null) throw new IllegalArgumentException("not a vibration: " + v);
            vibration(e).setCurrentVibration(info);
        });
        put("Data#travelTimeInTicks", Entity.class, e -> vibration(e).getTravelTimeInTicks(), (e, v) -> vibration(e).setTravelTimeInTicks((Integer) v));
        put("Data#reloadVibrationParticle", Entity.class, e -> vibration(e).shouldReloadVibrationParticle(), (e, v) -> vibration(e).setReloadVibrationParticle((Boolean) v));
        put("VibrationSelector#currentVibrationData", Entity.class, e -> ApiNbt.toApi(vibration(e).getSelectionStrategy().save()),
                (e, v) -> vibration(e).getSelectionStrategy().replace(ApiNbt.toServer((org.domi.furnace.api.nbt.NbtCompound) v)));
        put("Warden#poseStarts", org.domi.furnace.server.entity.Warden.class, org.domi.furnace.server.entity.Warden::poseStarts, null);
        put("AbstractArrow#piercingIgnoreEntityIds", AbstractArrow.class, a -> join(a.piercedEntityIds()),
                (a, v) -> a.piercedEntityIds(v == null ? null : new java.util.HashSet<>(split((String) v, Integer::valueOf))));
        put("AbstractArrow#piercedAndKilledEntities", AbstractArrow.class, a -> a.piercedAndKilled() == null ? null : uuids(a.piercedAndKilled()),
                (a, v) -> a.piercedAndKilled(v == null ? null : split((String) v, id -> rider(a, id))));
        put("LightningBolt#hitEntities", LightningBolt.class, b -> uuids(b.hitEntities()), null);
        put("Interaction#attack", Interaction.class, i -> action(i.lastAttackPlayer(), i.lastAttackTime()), (i, v) -> action((String) v, i::lastAttack));
        put("Interaction#interaction", Interaction.class, i -> action(i.lastInteractionPlayer(), i.lastInteractionTime()), (i, v) -> action((String) v, i::lastInteraction));
        put("Panda#rollDelta", Panda.class, Panda::rollDelta, (p, v) -> p.rollDelta(((double[]) v)[0], ((double[]) v)[2]));
        put("ZombieVillager#tradeOffers", ZombieVillager.class, z -> z.offers() == null ? null
                : z.offers().stream().map(o -> EntityHandle.MerchantHandle.toApi(o, Items.ALL)).toList(), (z, v) -> {
            if (v == null) {
                z.setOffers(null);
                return;
            }
            var offers = new org.domi.furnace.server.trade.MerchantOffers();
            for (Object r : (java.util.List<?>) v) offers.add(EntityHandle.MerchantHandle.toServer((org.domi.furnace.api.entity.MerchantRecipe) r, Items.ALL));
            z.setOffers(offers);
        });
        // 소문은 목록이라 {v: [...]} 로 싸서 오간다
        put("ZombieVillager#gossips", ZombieVillager.class, z -> {
            if (z.gossips() == null) return null;
            var box = new org.domi.furnace.server.net.io.nbt.NbtCompound();
            box.putList("v", z.gossips());
            return ApiNbt.toApi(box).toString();
        }, (z, v) -> z.setGossips(v == null ? null
                : ApiNbt.toServer((org.domi.furnace.api.nbt.NbtCompound) org.domi.furnace.api.nbt.Snbt.parse((String) v)).getList("v")));
        put("AreaEffectCloud#effects", AreaEffectCloud.class, c -> effects(c.customEffects()), (c, v) -> c.customEffects(effects(v)));
        put("Arrow#effects", org.domi.furnace.server.entity.Arrow.class, a -> effects(a.customEffects()), (a, v) -> a.customEffects(effects(v)));
        put("MushroomCow#stewEffects", Mooshroom.class, m -> m.stewEffectEntries() == null ? null
                : join(m.stewEffectEntries().stream().map(e -> e.getKey() + "=" + e.getValue()).toList()),
                (m, v) -> m.setStewEffectEntries(v == null ? null : split((String) v, e -> {
                    int at = e.indexOf('=');
                    return Map.entry(e.substring(0, at), Integer.valueOf(e.substring(at + 1)));
                })));
    }

    /** 거래 아이템 이름표(처음 쓸 때 한 번 읽는다). */
    private static final class Items {
        static final org.domi.furnace.server.world.ItemRegistry ALL = org.domi.furnace.server.world.ItemRegistry.load("items/" + org.domi.furnace.api.GameVersion.RESOURCE_TAG + ".txt");
    }

    /** 상태 효과 목록 ↔ 저장 꼴 태그 목록. */
    private static java.util.List<org.domi.furnace.api.nbt.NbtCompound> effects(java.util.List<org.domi.furnace.server.effect.MobEffectInstance> list) {
        return list.stream().map(e -> ApiNbt.toApi(e.save())).toList();
    }

    private static java.util.List<org.domi.furnace.server.effect.MobEffectInstance> effects(Object tags) {
        var out = new java.util.ArrayList<org.domi.furnace.server.effect.MobEffectInstance>();
        for (Object t : (java.util.List<?>) tags) {
            var e = org.domi.furnace.server.effect.MobEffectInstance.load(ApiNbt.toServer((org.domi.furnace.api.nbt.NbtCompound) t));
            if (e == null) throw new IllegalArgumentException("not an effect: " + t);
            out.add(e);
        }
        return out;
    }

    static String join(java.util.Collection<?> values) {
        return values == null ? null : values.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
    }

    private static <T> java.util.List<T> split(String joined, Function<String, T> of) {
        var out = new java.util.ArrayList<T>();
        if (!joined.isEmpty()) for (String s : joined.split(",")) out.add(of.apply(s));
        return out;
    }

    private static org.domi.furnace.server.entity.Leashable leashable(Entity e) {
        if (e instanceof org.domi.furnace.server.entity.Leashable l) return l;
        throw new IllegalArgumentException(e.type().name() + " cannot hold a leash");
    }

    /** 속성 목록 ↔ 쉼표로 이은 이름("minecraft:generic.max_health,…"). */
    static String names(java.util.List<org.domi.furnace.server.attribute.Attribute> attributes) {
        return join(attributes.stream().map(org.domi.furnace.server.attribute.Attribute::name).toList());
    }

    static java.util.List<org.domi.furnace.server.attribute.Attribute> attributes(Object names) {
        return split((String) names, n -> {
            var a = org.domi.furnace.server.attribute.Attribute.byName(n);
            if (a == null) throw new IllegalArgumentException("unknown attribute " + n);
            return a;
        });
    }

    private static String uuids(java.util.List<Rider> riders) {
        return join(riders.stream().map(r -> r instanceof Player p ? p.uuid() : ((Entity) r).uuid()).toList());
    }

    /** 이 엔티티의 레벨이 보는 엔티티·플레이어. 못 찾으면 IllegalArgumentException(조용히 빼지 않는다). */
    private static Rider rider(Entity near, String uuid) {
        var id = java.util.UUID.fromString(uuid);
        if (near.level().getTargetableByUuid(id) instanceof Rider r) return r;
        Entity e = near.level().entities().get(id);
        if (e == null) throw new IllegalArgumentException("no entity " + id + " in this region");
        return e;
    }

    /** 상호작용 기록 하나: "UUID 게임시각". */
    private static String action(java.util.UUID player, long time) { return player == null ? null : player + " " + time; }

    private static void action(String value, java.util.function.ObjLongConsumer<java.util.UUID> to) {
        if (value == null) {
            to.accept(null, 0L);
            return;
        }
        int at = value.indexOf(' ');
        to.accept(java.util.UUID.fromString(value.substring(0, at)), Long.parseLong(value.substring(at + 1)));
    }

    private CommonNamedFields() {}

    private static <E extends Entity> void put(String key, Class<E> owner, Function<E, Object> read, BiConsumer<E, Object> write) {
        OPS.put(key, new Op<>(owner, read, write));
    }

    /** 이 표가 맡는 이름이면 그 줄, 아니면 null. */
    static Op<?> of(String key) { return OPS.get(key); }
}
