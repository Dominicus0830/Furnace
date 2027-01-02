// 바닐라 Attributes 레지스트리(minecraft:attribute 순서 그대로): 기본값·최소·최대.
package org.domi.furnace.server.attribute;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.world.entity.ai.attributes.Attributes", "net.minecraft.world.entity.ai.attributes.Attribute"})
public final class Attribute {
    private static final List<Attribute> ALL = new ArrayList<>();
    private static final Map<String, Attribute> BY_NAME = new HashMap<>();

    public static final Attribute ARMOR = of("armor", 0, 0, 30);
    public static final Attribute ARMOR_TOUGHNESS = of("armor_toughness", 0, 0, 20);
    public static final Attribute ATTACK_DAMAGE = of("attack_damage", 2, 0, 2048);
    public static final Attribute ATTACK_KNOCKBACK = of("attack_knockback", 0, 0, 5);
    public static final Attribute ATTACK_SPEED = of("attack_speed", 4, 0, 1024);
    public static final Attribute BLOCK_BREAK_SPEED = of("block_break_speed", 1, 0, 1024);
    public static final Attribute BLOCK_INTERACTION_RANGE = of("block_interaction_range", 4.5, 0, 64);
    public static final Attribute BURNING_TIME = of("burning_time", 1, 0, 1024);
    public static final Attribute CAMERA_DISTANCE = of("camera_distance", 4, 0, 32);
    public static final Attribute EXPLOSION_KNOCKBACK_RESISTANCE = of("explosion_knockback_resistance", 0, 0, 1);
    public static final Attribute ENTITY_INTERACTION_RANGE = of("entity_interaction_range", 3, 0, 64);
    public static final Attribute FALL_DAMAGE_MULTIPLIER = of("fall_damage_multiplier", 1, 0, 100);
    public static final Attribute FLYING_SPEED = of("flying_speed", 0.4, 0, 1024);
    public static final Attribute FOLLOW_RANGE = of("follow_range", 32, 0, 2048);
    public static final Attribute GRAVITY = of("gravity", 0.08, -1, 1);
    public static final Attribute JUMP_STRENGTH = of("jump_strength", 0.42F, 0, 32);   // 바닐라 기본값은 float 리터럴 0.42F 를 double 로 넓힌 값
    public static final Attribute KNOCKBACK_RESISTANCE = of("knockback_resistance", 0, 0, 1);
    public static final Attribute LUCK = of("luck", 0, -1024, 1024);
    public static final Attribute MAX_ABSORPTION = of("max_absorption", 0, 0, 2048);
    public static final Attribute MAX_HEALTH = of("max_health", 20, 1, 1024);
    public static final Attribute MINING_EFFICIENCY = of("mining_efficiency", 0, 0, 1024);
    public static final Attribute MOVEMENT_EFFICIENCY = of("movement_efficiency", 0, 0, 1);
    public static final Attribute MOVEMENT_SPEED = of("movement_speed", 0.7, 0, 1024);
    public static final Attribute OXYGEN_BONUS = of("oxygen_bonus", 0, 0, 1024);
    public static final Attribute SAFE_FALL_DISTANCE = of("safe_fall_distance", 3, -1024, 1024);
    public static final Attribute SCALE = of("scale", 1, 0.0625, 16);
    public static final Attribute SNEAKING_SPEED = of("sneaking_speed", 0.3, 0, 1);
    public static final Attribute SPAWN_REINFORCEMENTS = of("spawn_reinforcements", 0, 0, 1);
    public static final Attribute STEP_HEIGHT = of("step_height", 0.6, 0, 10);
    public static final Attribute SUBMERGED_MINING_SPEED = of("submerged_mining_speed", 0.2, 0, 20);
    public static final Attribute SWEEPING_DAMAGE_RATIO = of("sweeping_damage_ratio", 0, 0, 1);
    public static final Attribute TEMPT_RANGE = of("tempt_range", 10, 0, 2048);
    public static final Attribute WATER_MOVEMENT_EFFICIENCY = of("water_movement_efficiency", 0, 0, 1);
    public static final Attribute WAYPOINT_TRANSMIT_RANGE = of("waypoint_transmit_range", 0, 0, 6.0E7);
    public static final Attribute WAYPOINT_RECEIVE_RANGE = of("waypoint_receive_range", 0, 0, 6.0E7);

    private final int id;
    private final String name;
    private final double base, min, vanillaMax;
    private volatile double configured;   // 운영자가 정한 상한(furnace.properties attribute.*.max). 정하지 않으면 vanillaMax
    private volatile double max;   // 보통 configured. 플러그인이 올리면 그 값(AttributeLimits)

    private Attribute(int id, String name, double base, double min, double max) {
        this.id = id;
        this.name = name;
        this.base = base;
        this.min = min;
        this.vanillaMax = max;
        this.configured = max;
        this.max = max;
    }

    private static Attribute of(String name, double base, double min, double max) {
        Attribute a = new Attribute(ALL.size(), "minecraft:" + name, base, min, max);
        ALL.add(a);
        BY_NAME.put(a.name, a);
        return a;
    }

    public static Attribute byName(String name) {
        if (name != null && name.indexOf(':') < 0) name = "minecraft:" + name;
        return BY_NAME.get(name);
    }

    public static Attribute byId(int id) { return ALL.get(id); }

    public int id() { return id; }

    public String name() { return name; }

    /** 클라이언트에 보내는 속성인가(바닐라 setSyncable). 공격력·밀치기·따라가기·밀려남 저항·폭발 저항·좀비 지원군·위치 표시 거리 둘은 서버 전용. */
    public boolean syncable() {
        return this != ATTACK_DAMAGE && this != ATTACK_KNOCKBACK && this != FOLLOW_RANGE && this != KNOCKBACK_RESISTANCE
                && this != EXPLOSION_KNOCKBACK_RESISTANCE && this != SPAWN_REINFORCEMENTS
                && this != WAYPOINT_TRANSMIT_RANGE && this != WAYPOINT_RECEIVE_RANGE;
    }

    public double defaultValue() { return base; }

    public double sanitize(double v) { return Double.isNaN(v) ? min : Math.clamp(v, min, max); }

    public double max() { return max; }

    /** 상한을 설정 값과 value 가운데 큰 값으로(AttributeLimits). */
    public void raiseMax(double value) { this.max = Math.max(configured, value); }

    /** 운영자 설정 상한(기동 때, 플러그인을 켜기 전). value 가 0 이하면 바닐라 상한으로 돌린다. */
    public void configureMax(double value) {
        double m = value > 0 ? value : vanillaMax;
        this.configured = m;
        this.max = m;
    }
}
