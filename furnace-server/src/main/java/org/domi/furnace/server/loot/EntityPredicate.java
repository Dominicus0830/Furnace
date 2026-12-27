// 바닐라 1.20.1 EntityPredicate — 엔티티 종류·거리·위치·효과·NBT·깃발·장비·종류별 조건·탈것·승객·표적·팀.
// 조건이 없거나 null 이면 parse 가 null 을 돌려준다(바닐라 ANY — 엔티티가 없어도 맞는다). 빈 객체 {} 는 ANY 가 아니라 "엔티티가 있기만 하면" 이다.
package org.domi.furnace.server.loot;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtTags;

@VanillaPort({"net.minecraft.advancements.critereon.EntityPredicate", "net.minecraft.advancements.critereon.EntityTypePredicate",
        "net.minecraft.advancements.critereon.DistancePredicate", "net.minecraft.advancements.critereon.MobEffectsPredicate",
        "net.minecraft.advancements.critereon.NbtPredicate", "net.minecraft.advancements.critereon.EntityFlagsPredicate",
        "net.minecraft.advancements.critereon.EntityEquipmentPredicate"})
public record EntityPredicate(String type, Distance distance, LocationPredicate location, LocationPredicate steppingOn,
                              Map<String, Effect> effects, NbtCompound nbt, Map<String, Boolean> flags, Map<String, ItemPredicate> equipment,
                              EntitySubPredicate specific, EntityPredicate vehicle, EntityPredicate passenger,
                              EntityPredicate targetedEntity, String team) {

    /** 바닐라 MobEffectsPredicate.MobEffectInstancePredicate. */
    public record Effect(Bounds amplifier, Bounds duration, Boolean ambient, Boolean visible) {
        boolean matches(LootEntity.Effect a) {
            return a != null && amplifier.matches(a.amplifier()) && duration.matches(a.duration())
                    && (ambient == null || ambient == a.ambient()) && (visible == null || visible == a.visible());
        }
    }

    /** 바닐라 DistancePredicate: 축은 절댓값, horizontal·absolute 는 제곱끼리, 차이는 float 으로 낸다. */
    public record Distance(Bounds x, Bounds y, Bounds z, Bounds horizontal, Bounds absolute) {

        public static Distance parse(JsonElement e) {
            if (LootJson.absent(e)) return null;
            JsonObject d = LootJson.object(e, "distance");
            return new Distance(Bounds.doubles(d.get("x")), Bounds.doubles(d.get("y")), Bounds.doubles(d.get("z")),
                    Bounds.doubles(d.get("horizontal")), Bounds.doubles(d.get("absolute")));
        }

        public boolean matches(double[] a, double[] b) {
            float dx = (float) (a[0] - b[0]), dy = (float) (a[1] - b[1]), dz = (float) (a[2] - b[2]);
            if (!x.matches(Math.abs(dx)) || !y.matches(Math.abs(dy)) || !z.matches(Math.abs(dz))) return false;
            return horizontal.matchesSqr(dx * dx + dz * dz) && absolute.matchesSqr(dx * dx + dy * dy + dz * dz);
        }
    }

    /** nbt 조건이 하나라도 읽혔나(떠 두는 쪽이 NBT 를 미리 복사할지 정하는 용도). */
    public static volatile boolean nbtUsed;

    /**
     * player looking_at 조건이 스냅샷 경로(처치·피해·execute 문맥)에서 쓰일 수 있게 읽혔나(시선 검사는 비싸서 그때만 떠 둔다).
     * 발전 과제 player 조건은 소유 스레드의 살아 있는 보기로 평가하므로 {@link #liveViewOnly} 로 읽을 때는 켜지 않는다
     * (바닐라 망원경 발전 과제 3종 때문에 늘 켜져 있는 것을 막는다).
     */
    public static volatile boolean lookingAtUsed;

    /** type_specific 변종 조건이 하나라도 읽혔나(변종은 저장 NBT 를 거치므로 쓰일 때만 미리 읽는다). */
    public static volatile boolean variantUsed;

    /** 이 스레드가 읽는 조건은 살아 있는 보기로만 평가된다(발전 과제 player 조건). */
    static final ThreadLocal<Boolean> LIVE_VIEW_ONLY = ThreadLocal.withInitial(() -> false);

    /** 발전 과제 player 조건 읽기를 감싼다: 그 안의 looking_at 은 lookingAtUsed 를 켜지 않는다. */
    public static <T> T liveViewOnly(java.util.function.Supplier<T> parse) {
        boolean before = LIVE_VIEW_ONLY.get();
        LIVE_VIEW_ONLY.set(true);
        try {
            return parse.get();
        } finally {
            LIVE_VIEW_ONLY.set(before);
        }
    }

    private static final Set<String> KEYS = Set.of("type", "distance", "location", "stepping_on", "effects", "nbt", "flags", "equipment",
            "type_specific", "vehicle", "passenger", "targeted_entity", "team");
    private static final List<String> SLOTS = List.of("head", "chest", "legs", "feet", "mainhand", "offhand");
    private static final List<String> FLAGS = List.of("is_on_fire", "is_sneaking", "is_sprinting", "is_swimming", "is_baby");

    public static EntityPredicate parse(JsonElement e, LootRegistries regs) {
        if (LootJson.absent(e)) return null;
        JsonObject o = LootJson.object(e, "entity");
        // 바닐라는 모르는 키를 조용히 넘긴다 — 데이터 팩 오타를 찾기 쉽게 한 줄 남긴다
        for (String k : o.keySet()) {
            if (!KEYS.contains(k)) org.slf4j.LoggerFactory.getLogger(EntityPredicate.class).warn(Lang.t("loot.entity-condition-unsupported", k));
        }
        String type = type(o.get("type"), regs);
        Distance distance = Distance.parse(o.get("distance"));
        LocationPredicate location = LocationPredicate.parse(o.get("location"), regs), steppingOn = LocationPredicate.parse(o.get("stepping_on"), regs);
        Map<String, Effect> effects = effects(o.get("effects"), regs);
        NbtCompound nbt = LocationPredicate.nbt(o.get("nbt"));
        if (nbt != null) nbtUsed = true;
        Map<String, Boolean> flags = new LinkedHashMap<>();
        if (!LootJson.absent(o.get("flags"))) {
            JsonObject f = LootJson.object(o.get("flags"), "entity flags");
            for (String k : FLAGS) if (f.has(k)) flags.put(k, LootJson.bool(f.get(k), k));
        }
        Map<String, ItemPredicate> equipment = null;
        if (!LootJson.absent(o.get("equipment"))) {
            JsonObject q = LootJson.object(o.get("equipment"), "equipment");
            equipment = new LinkedHashMap<>();
            for (String k : SLOTS) if (!LootJson.absent(q.get(k))) equipment.put(k, ItemPredicate.parse(q.get(k), regs));
        }
        return new EntityPredicate(type, distance, location, steppingOn, effects, nbt, flags, equipment, EntitySubPredicate.parse(o.get("type_specific"), regs),
                parse(o.get("vehicle"), regs), parse(o.get("passenger"), regs), parse(o.get("targeted_entity"), regs),
                o.has("team") ? LootJson.string(o.get("team"), "team") : null);
    }

    /** EntityTypePredicate: "#태그" 또는 종류 하나(목록은 받지 않는다). */
    private static String type(JsonElement e, LootRegistries regs) {
        if (LootJson.absent(e)) return null;
        String s = LootJson.string(e, "type");
        if (s.startsWith("#")) return "#" + LootJson.id(s.substring(1));
        String id = LootJson.id(s);
        if (!regs.exists("minecraft:entity_type", id)) throw new LootParseException("Unknown entity type '" + id + "'");
        return id;
    }

    /** MobEffectsPredicate.fromJson: 효과 이름 → 값 조건. 없거나 null 이면 null. */
    public static Map<String, Effect> effects(JsonElement e, LootRegistries regs) {
        if (LootJson.absent(e)) return null;
        Map<String, Effect> out = new LinkedHashMap<>();
        for (var x : LootJson.object(e, "effects").entrySet()) {
            String id = LootJson.id(x.getKey());
            if (!regs.exists("minecraft:mob_effect", id)) throw new LootParseException("Unknown effect '" + id + "'");
            JsonObject v = LootJson.object(x.getValue(), x.getKey());
            out.put(id, new Effect(Bounds.ints(v.get("amplifier")), Bounds.ints(v.get("duration")),
                    LootJson.optionalBool(v, "ambient"), LootJson.optionalBool(v, "visible")));
        }
        return out;
    }

    /** MobEffectsPredicate.matches: 조건이 있으면 살아 있는 것(LivingEntity)이어야 한다. */
    public static boolean effectsMatch(Map<String, Effect> effects, LootEntity entity) {
        if (effects == null) return true;
        if (!entity.isLiving()) return false;
        if (effects.isEmpty()) return true;
        var actual = entity.effects();
        for (var e : effects.entrySet()) if (!e.getValue().matches(actual.get(e.getKey()))) return false;
        return true;
    }

    public boolean matches(LootContext ctx, double[] origin, LootEntity entity) {
        if (entity == null) return false;
        LootRegistries regs = ctx.registries();
        if (type != null && !(type.startsWith("#") ? regs.tag("minecraft:entity_type", type.substring(1)).contains(entity.type()) : type.equals(entity.type()))) return false;
        if (distance != null) {
            double[] pos = entity.position();
            if (origin == null || pos == null || !distance.matches(origin, pos)) return false;
        }
        if (location != null && !location.matches(ctx, entity.position())) return false;
        if (steppingOn != null && !steppingOn.matches(ctx, entity.steppingOnPos())) return false;
        if (!effectsMatch(effects, entity)) return false;
        if (nbt != null) {
            var tag = entity.nbt();
            if (tag == null || !NbtTags.compareNbt(nbt, tag, true)) return false;
        }
        for (var f : flags.entrySet()) if (!flag(entity, f.getKey(), f.getValue())) return false;
        if (equipment != null) {
            if (!entity.isLiving()) return false;
            for (var q : equipment.entrySet()) if (!q.getValue().test(entity.equipment(q.getKey()), regs)) return false;
        }
        if (specific != null && !specific.matches(ctx, origin, entity)) return false;
        if (vehicle != null && !vehicle.matches(ctx, origin, entity.vehicle())) return false;
        if (passenger != null) {
            boolean any = false;
            for (LootEntity p : entity.passengers()) if (passenger.matches(ctx, origin, p)) { any = true; break; }
            if (!any) return false;
        }
        if (targetedEntity != null && !targetedEntity.matches(ctx, origin, entity.targetedEntity())) return false;
        return team == null || team.equals(entity.team());
    }

    private static boolean flag(LootEntity e, String name, boolean want) {
        return switch (name) {
            case "is_on_fire" -> e.isOnFire() == want;
            case "is_sneaking" -> e.isCrouching() == want;
            case "is_sprinting" -> e.isSprinting() == want;
            case "is_swimming" -> e.isSwimming() == want;
            default -> !e.isLiving() || e.isBaby() == want;   // is_baby 는 살아 있는 것에만 묻는다
        };
    }
}
